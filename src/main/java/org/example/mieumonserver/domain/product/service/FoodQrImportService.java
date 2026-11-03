package org.example.mieumonserver.domain.product.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.example.mieumonserver.domain.ingredient.service.IngredientService;
import org.example.mieumonserver.domain.ingredient.util.IngredientNameMatcher;
import org.example.mieumonserver.domain.ocr.util.IngredientTextParser;
import org.example.mieumonserver.domain.product.dto.response.ProductSummaryResponse;
import org.example.mieumonserver.domain.product.entity.Nutrition;
import org.example.mieumonserver.domain.product.entity.NutritionBasis;
import org.example.mieumonserver.domain.product.entity.Product;
import org.example.mieumonserver.domain.product.entity.ProductIngredient;
import org.example.mieumonserver.domain.product.entity.ProductSource;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.foodqr.FoodQrClient;
import org.example.mieumonserver.global.foodqr.FoodQrNutrient;
import org.example.mieumonserver.global.foodqr.FoodQrProduct;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 자체 DB에 없는 바코드를 푸드QR API로 조회해 캐싱한다 (기획서 v1 §2, §11.3의 캐싱 전략).
 * 알레르기 정보는 전용 컬럼/테이블이 없어 원재료 목록에 합쳐 성분 마스터에 매칭한 뒤
 * {@code product_ingredients}에 저장한다 — {@code domain/product/CLAUDE.md} 참고.
 */
@Slf4j
@Service
public class FoodQrImportService {

    private static final Set<String> IMPORT_NUTRIENT_NAMES = Set.of("열량", "나트륨", "탄수화물", "당류", "지방", "단백질");

    private final FoodQrClient foodQrClient;
    private final FoodQrProductWriter foodQrProductWriter;
    private final IngredientService ingredientService;

    public FoodQrImportService(
            FoodQrClient foodQrClient, FoodQrProductWriter foodQrProductWriter, IngredientService ingredientService) {
        this.foodQrClient = foodQrClient;
        this.foodQrProductWriter = foodQrProductWriter;
        this.ingredientService = ingredientService;
    }

    /**
     * 외부 API 호출은 여러 번의 HTTP 요청이라 수 초가 걸릴 수 있어 트랜잭션 없이(NOT_SUPPORTED) 조회하고,
     * 저장만 {@link FoodQrProductWriter}가 자기 쓰기 트랜잭션으로 한다. NOT_SUPPORTED는 호출자의
     * 트랜잭션을 일시 중단할 뿐 그 커넥션을 반납하지는 않으므로, 호출자({@link ProductService#list})도
     * 트랜잭션 없이 호출해야 커넥션을 붙잡지 않는다.
     *
     * <p>같은 바코드를 두 요청이 거의 동시에 임포트하면 둘 다 캐시 미스로 보고 저장을 시도한다. 진 쪽은
     * barcode UNIQUE 위반으로 writer 트랜잭션이 롤백되는데, 그 예외를 <b>트랜잭션 밖인 여기서</b> 잡아야
     * {@code ProductService.list()}가 문서화한 "실패해도 빈 리스트로 폴백"이 지켜진다(트랜잭션 안에서
     * 잡으면 커밋 시점에 {@code UnexpectedRollbackException}이 나 500이 된다 —
     * {@code FoodQrImportConcurrencyTest}). 다음 조회부터는 이긴 쪽이 저장한 제품을 자체 DB에서 찾는다.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public Optional<ProductSummaryResponse> importByBarcode(String barcode) {
        Optional<FoodQrProduct> fetched;
        try {
            fetched = foodQrClient.findByBarcode(barcode);
        } catch (BusinessException e) {
            log.warn("푸드QR 조회 실패: barcode={}, message={}", barcode, e.getMessage());
            return Optional.empty();
        }
        if (fetched.isEmpty()) {
            return Optional.empty();
        }

        try {
            return Optional.of(ProductSummaryResponse.from(
                    saveNew(barcode, fetched.get(), ingredientService.ingredientIdLookup())));
        } catch (DataIntegrityViolationException e) {
            log.warn("푸드QR 임포트 동시성 충돌: barcode={}", barcode);
            return Optional.empty();
        }
    }

    /**
     * 카탈로그 동기화용: 자체 DB에 없는 제품을 받아 저장한다. 푸드QR에 상세정보가 없으면 false다.
     * {@code importByBarcode}와 달리 조회 실패({@code BusinessException})와 저장 경쟁
     * ({@code DataIntegrityViolationException})을 삼키지 않는다 — 동기화가 실패 횟수를 세서 멈출지 정한다.
     * {@code ingredientIdByText}는 동기화 한 번에 한 번만 만들어 넘긴다(제품마다 성분 마스터 전체를 읽지 않게).
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public boolean importNew(String barcode, Map<String, Long> ingredientIdByText) {
        Optional<FoodQrProduct> fetched = foodQrClient.findByBarcode(barcode);
        fetched.ifPresent(data -> saveNew(barcode, data, ingredientIdByText));
        return fetched.isPresent();
    }

    /** 카탈로그 동기화용: 이미 저장된 푸드QR 제품을 다시 받아 덮어쓴다. 푸드QR에 상세정보가 없으면 false다. */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public boolean refresh(Product existing, Map<String, Long> ingredientIdByText) {
        Optional<FoodQrProduct> fetched = foodQrClient.findByBarcode(existing.getBarcode());
        fetched.ifPresent(data -> foodQrProductWriter.refresh(
                existing.getId(),
                data,
                buildIngredients(existing, data, ingredientIdByText),
                buildNutrition(existing, data)));
        return fetched.isPresent();
    }

    private Product saveNew(String barcode, FoodQrProduct data, Map<String, Long> ingredientIdByText) {
        Product product = Product.builder()
                .barcode(barcode)
                .name(data.name())
                .manufacturer(data.manufacturer())
                .category(data.category())
                .source(ProductSource.MFDS_API)
                .externalId(data.externalId())
                .externalModifiedOn(data.lastModifiedOn())
                .build();
        return foodQrProductWriter.save(
                product, buildIngredients(product, data, ingredientIdByText), buildNutrition(product, data));
    }

    private List<ProductIngredient> buildIngredients(
            Product product, FoodQrProduct data, Map<String, Long> ingredientIdByText) {
        List<String> names = new ArrayList<>(IngredientTextParser.parse(data.rawIngredientText()));
        for (String allergen : data.allergens()) {
            if (allergen != null && !names.contains(allergen)) {
                names.add(allergen);
            }
        }
        if (names.isEmpty()) {
            return List.of();
        }

        Set<Long> added = new HashSet<>();
        List<ProductIngredient> ingredients = new ArrayList<>();
        int order = 0;
        for (String name : names) {
            Long ingredientId = IngredientNameMatcher.find(ingredientIdByText, name);
            if (ingredientId == null || !added.add(ingredientId)) {
                continue;
            }
            ingredients.add(ProductIngredient.builder()
                    .product(product)
                    .ingredientId(ingredientId)
                    .displayOrder(order++)
                    .build());
        }
        return ingredients;
    }

    /** 가져올 영양성분이 하나도 없으면 null — 빈 영양정보 행을 만들지 않는다. */
    private Nutrition buildNutrition(Product product, FoodQrProduct data) {
        Map<String, FoodQrNutrient> byName = data.nutrients().stream()
                .filter(n -> n.name() != null && IMPORT_NUTRIENT_NAMES.contains(n.name()))
                .collect(Collectors.toMap(FoodQrNutrient::name, n -> n, (first, second) -> first));
        if (byName.isEmpty()) {
            return null;
        }

        return Nutrition.builder()
                .product(product)
                .basis(NutritionBasis.PER_TOTAL)
                .totalContent(data.totalContent())
                .totalContentUnit(data.totalContentUnit())
                .calories(toInt(byName.get("열량")))
                .sodium(toDecimal(byName.get("나트륨")))
                .carbohydrate(toDecimal(byName.get("탄수화물")))
                .sugar(toDecimal(byName.get("당류")))
                .fat(toDecimal(byName.get("지방")))
                .protein(toDecimal(byName.get("단백질")))
                .build();
    }

    private Integer toInt(FoodQrNutrient nutrient) {
        if (nutrient == null || nutrient.amount() == null) {
            return null;
        }
        return nutrient.amount().setScale(0, RoundingMode.HALF_UP).intValue();
    }

    private BigDecimal toDecimal(FoodQrNutrient nutrient) {
        return nutrient == null ? null : nutrient.amount();
    }

}
