package org.example.mieumonserver.domain.product.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.example.mieumonserver.domain.ingredient.repository.IngredientAliasRepository;
import org.example.mieumonserver.domain.ingredient.repository.IngredientRepository;
import org.example.mieumonserver.domain.ingredient.util.IngredientNameMatcher;
import org.example.mieumonserver.domain.ocr.util.IngredientTextParser;
import org.example.mieumonserver.domain.product.dto.response.ProductSummaryResponse;
import org.example.mieumonserver.domain.product.entity.Nutrition;
import org.example.mieumonserver.domain.product.entity.NutritionBasis;
import org.example.mieumonserver.domain.product.entity.Product;
import org.example.mieumonserver.domain.product.entity.ProductIngredient;
import org.example.mieumonserver.domain.product.entity.ProductSource;
import org.example.mieumonserver.domain.product.repository.NutritionRepository;
import org.example.mieumonserver.domain.product.repository.ProductIngredientRepository;
import org.example.mieumonserver.domain.product.repository.ProductRepository;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.foodqr.FoodQrClient;
import org.example.mieumonserver.global.foodqr.FoodQrNutrient;
import org.example.mieumonserver.global.foodqr.FoodQrProduct;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 자체 DB에 없는 바코드를 푸드QR API로 조회해 캐싱한다 (기획서 v1 §2, §11.3의 캐싱 전략).
 * 알레르기 정보는 전용 컬럼/테이블이 없어 원재료와 동일하게 {@code ingredients}(type=ALLERGEN)
 * 마스터 매칭을 거쳐 {@code product_ingredients}에 저장한다 — {@code domain/product/CLAUDE.md} 참고.
 */
@Slf4j
@Service
public class FoodQrImportService {

    private static final Set<String> IMPORT_NUTRIENT_NAMES = Set.of("열량", "나트륨", "탄수화물", "당류", "지방", "단백질");

    private final FoodQrClient foodQrClient;
    private final ProductRepository productRepository;
    private final ProductIngredientRepository productIngredientRepository;
    private final NutritionRepository nutritionRepository;
    private final IngredientRepository ingredientRepository;
    private final IngredientAliasRepository ingredientAliasRepository;

    public FoodQrImportService(
            FoodQrClient foodQrClient,
            ProductRepository productRepository,
            ProductIngredientRepository productIngredientRepository,
            NutritionRepository nutritionRepository,
            IngredientRepository ingredientRepository,
            IngredientAliasRepository ingredientAliasRepository) {
        this.foodQrClient = foodQrClient;
        this.productRepository = productRepository;
        this.productIngredientRepository = productIngredientRepository;
        this.nutritionRepository = nutritionRepository;
        this.ingredientRepository = ingredientRepository;
        this.ingredientAliasRepository = ingredientAliasRepository;
    }

    /**
     * 호출자({@link ProductService#list})가 readOnly 트랜잭션 안에 있을 수 있어
     * {@code REQUIRES_NEW}로 별도 쓰기 트랜잭션을 강제한다 — 그러지 않으면 바깥 readOnly
     * 트랜잭션에 편승해 Hibernate가 flush를 하지 않고, 저장이 조용히 무시된다.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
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

        FoodQrProduct data = fetched.get();
        Product product = productRepository.save(Product.builder()
                .barcode(barcode)
                .name(data.name())
                .manufacturer(data.manufacturer())
                .category(data.category())
                .source(ProductSource.MFDS_API)
                .externalId(data.externalId())
                .build());

        saveIngredients(product, data);
        saveNutrition(product, data);

        return Optional.of(ProductSummaryResponse.from(product));
    }

    private void saveIngredients(Product product, FoodQrProduct data) {
        List<String> names = new ArrayList<>(IngredientTextParser.parse(data.rawIngredientText()));
        for (String allergen : data.allergens()) {
            if (allergen != null && !names.contains(allergen)) {
                names.add(allergen);
            }
        }
        if (names.isEmpty()) {
            return;
        }

        Map<String, Long> ingredientIdByText = buildIngredientIdLookup();
        Set<Long> added = new HashSet<>();
        List<ProductIngredient> toSave = new ArrayList<>();
        int order = 0;
        for (String name : names) {
            Long ingredientId = IngredientNameMatcher.find(ingredientIdByText, name);
            if (ingredientId == null || !added.add(ingredientId)) {
                continue;
            }
            toSave.add(ProductIngredient.builder()
                    .product(product)
                    .ingredientId(ingredientId)
                    .displayOrder(order++)
                    .build());
        }
        productIngredientRepository.saveAll(toSave);
    }

    private void saveNutrition(Product product, FoodQrProduct data) {
        Map<String, FoodQrNutrient> byName = data.nutrients().stream()
                .filter(n -> IMPORT_NUTRIENT_NAMES.contains(n.name()))
                .collect(Collectors.toMap(FoodQrNutrient::name, n -> n, (first, second) -> first));
        if (byName.isEmpty()) {
            return;
        }

        nutritionRepository.save(Nutrition.builder()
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
                .build());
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

    /**
     * 이름/별칭 → 성분 ID 맵. {@code RawIngredientScanService.buildIngredientIdLookup()}과
     * 동일한 방식(findAll 2회)이다 — 성분 마스터가 커지면 함께 인덱스 조회로 바꿔야 한다.
     */
    private Map<String, Long> buildIngredientIdLookup() {
        Map<String, Long> lookup = new HashMap<>();
        ingredientRepository.findAll().forEach(ingredient -> lookup.put(ingredient.getName().trim(), ingredient.getId()));
        ingredientAliasRepository
                .findAll()
                .forEach(alias -> lookup.put(alias.getAliasName().trim(), alias.getIngredient().getId()));
        return lookup;
    }
}
