package org.example.mieumonserver.domain.product.service;

import java.util.List;
import java.util.Map;
import org.example.mieumonserver.domain.ingredient.service.IngredientService;
import org.example.mieumonserver.domain.product.dto.request.ProductCreateRequest;
import org.example.mieumonserver.domain.product.dto.request.ProductUpdateRequest;
import org.example.mieumonserver.domain.product.dto.response.NutritionResponse;
import org.example.mieumonserver.domain.product.dto.response.ProductCategoryResponse;
import org.example.mieumonserver.domain.product.dto.response.ProductDetailResponse;
import org.example.mieumonserver.domain.product.dto.response.ProductIngredientResponse;
import org.example.mieumonserver.domain.product.dto.response.ProductSummaryResponse;
import org.example.mieumonserver.domain.product.entity.Product;
import org.example.mieumonserver.domain.product.entity.ProductIngredient;
import org.example.mieumonserver.domain.product.entity.ProductSource;
import org.example.mieumonserver.domain.product.repository.NutritionRepository;
import org.example.mieumonserver.domain.product.repository.ProductIngredientRepository;
import org.example.mieumonserver.domain.product.repository.ProductRepository;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.springframework.data.domain.PageRequest;
import org.example.mieumonserver.global.common.SliceResponse;
import org.example.mieumonserver.global.config.CacheConfig;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@Transactional(readOnly = true)
public class ProductService {

    /**
     * 바코드 없는 제품은 (name, manufacturer)로 식별한다(기획서 v1 §11.1 이슈#7). DB 유니크 제약은 걸지
     * 않고 애플리케이션에서만 확인한다 — 같은 제조사의 다른 맛·용량이 실제로 같은 이름을 쓸 수 있어
     * 하드 제약은 오탐 위험이 있고, 기존 데이터에 이미 중복이 있으면 마이그레이션이 실패한다. 바코드가
     * 있는 제품은 바코드로 식별하므로 이 확인을 하지 않고, 비교 대상에도 넣지 않는다(바코드 없는 제품끼리만 본다).
     */
    private static final String DUPLICATE_NAME_MANUFACTURER_MESSAGE = "바코드 없이 같은 이름·제조사로 등록된 제품이 이미 있습니다.";

    private final ProductRepository productRepository;
    private final ProductIngredientRepository productIngredientRepository;
    private final NutritionRepository nutritionRepository;
    private final IngredientService ingredientService;
    private final FoodQrImportService foodQrImportService;
    private final ProductSearchReader productSearchReader;

    public ProductService(
            ProductRepository productRepository,
            ProductIngredientRepository productIngredientRepository,
            NutritionRepository nutritionRepository,
            IngredientService ingredientService,
            FoodQrImportService foodQrImportService,
            ProductSearchReader productSearchReader) {
        this.productRepository = productRepository;
        this.productIngredientRepository = productIngredientRepository;
        this.nutritionRepository = nutritionRepository;
        this.ingredientService = ingredientService;
        this.foodQrImportService = foodQrImportService;
        this.productSearchReader = productSearchReader;
    }

    @Transactional
    @CacheEvict(cacheNames = {CacheConfig.PRODUCT_CATEGORIES, CacheConfig.PRODUCT_SEARCH}, allEntries = true)
    public ProductSummaryResponse create(ProductCreateRequest request) {
        // 빈 문자열 바코드를 실제 바코드로 저장하면 두 번째 "바코드 없는" 제품부터 바코드 중복으로 막힌다.
        String barcode = Product.normalizeBarcode(request.barcode());
        if (barcode != null && productRepository.existsByBarcode(barcode)) {
            throw new BusinessException(ErrorCode.DUPLICATE_RESOURCE, "이미 등록된 바코드입니다.");
        }
        if (barcode == null
                && productRepository.existsByNameAndManufacturerAndBarcodeIsNull(request.name(), request.manufacturer())) {
            throw new BusinessException(ErrorCode.DUPLICATE_RESOURCE, DUPLICATE_NAME_MANUFACTURER_MESSAGE);
        }
        Product product = Product.builder()
                .barcode(barcode)
                .name(request.name())
                .manufacturer(request.manufacturer())
                .brand(request.brand())
                .category(request.category())
                .imageUrl(request.imageUrl())
                .source(ProductSource.SELF)
                .recommendedAgeMonth(request.recommendedAgeMonth())
                .build();
        return ProductSummaryResponse.from(productRepository.save(product));
    }

    /**
     * 바코드는 제품을 하나로 특정하므로 다른 조건보다 우선한다. 나머지 둘은 함께 걸 수 있다
     * (예: 특정 카테고리 안에서 이름 검색). 빈 문자열은 조건을 걸지 않은 것으로 본다 —
     * 프론트가 입력값을 비웠을 때 결과가 0건이 되지 않게 한다.
     *
     * <p>트랜잭션 없이(NOT_SUPPORTED) 실행한다 — 바코드 미스 시 푸드QR 외부 호출이 이어지는데,
     * 여기서 readOnly 트랜잭션을 열어두면 그 호출 내내 커넥션을 붙잡은 채 임포트 저장용 커넥션을 하나
     * 더 요구한다. 동시 임포트가 풀 크기만큼 몰리면 서로 커넥션을 기다리며 멈춘다. 각 조회는
     * Repository가 자기 트랜잭션으로 처리하고, 응답 변환은 지연 로딩 없는 기본 컬럼만 쓴다.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public SliceResponse<ProductSummaryResponse> list(
            String keyword, String rawBarcode, String category, int page, int size) {
        String barcode = Product.normalizeBarcode(rawBarcode);
        if (barcode != null) {
            return SliceResponse.of(findOrImportByBarcode(barcode), false);
        }
        // 앞 페이지는 캐시된다(ProductSearchReader). 키가 겹치도록 빈 값과 size 상한을 여기서 맞춘다.
        return productSearchReader.search(
                blankToNull(keyword), blankToNull(category), page, Math.min(size, SliceResponse.MAX_SIZE));
    }

    /**
     * 자체 DB에 없으면 푸드QR API로 조회 후 캐싱한다 — 실패해도 예외를 올리지 않고 빈 리스트로 폴백한다
     * (FoodQrImportService 참고). 바코드는 제품을 하나로 특정하므로 페이지를 나누지 않는다.
     */
    private List<ProductSummaryResponse> findOrImportByBarcode(String barcode) {
        return productRepository
                .findByBarcode(barcode)
                .map(product -> List.of(ProductSummaryResponse.from(product)))
                .orElseGet(() -> foodQrImportService
                        .importByBarcode(barcode)
                        .map(List::of)
                        .orElseGet(List::of));
    }

    /**
     * 홈 화면마다 호출되지만 결과는 제품이 추가·수정될 때만 바뀐다 — 제품 전체를 GROUP BY하는 쿼리라
     * 부하 테스트에서 DB 시간 2위였다. {@link CacheConfig#PRODUCT_CATEGORIES}에 캐시하고, 제품을
     * 바꾸는 메서드({@code create}/{@code update}, {@code FoodQrProductWriter})가 검색 캐시와 함께 커밋 뒤에 비운다.
     */
    @Cacheable(CacheConfig.PRODUCT_CATEGORIES)
    public List<ProductCategoryResponse> listCategories() {
        return productRepository.findCategoryCounts().stream()
                .map(count -> new ProductCategoryResponse(count.getCategory(), count.getProductCount()))
                .toList();
    }

    private String blankToNull(String value) {
        return StringUtils.hasText(value) ? value : null;
    }

    public List<ProductSummaryResponse> getSummaries(List<Long> productIds) {
        return productRepository.findAllById(productIds).stream()
                .map(ProductSummaryResponse::from)
                .toList();
    }

    public List<Long> findSameCategoryProductIds(String category, Long excludeProductId, int limit) {
        return productRepository.findByCategoryAndIdNot(category, excludeProductId, PageRequest.of(0, limit)).stream()
                .map(Product::getId)
                .toList();
    }

    public ProductDetailResponse getDetail(Long productId) {
        Product product = getProduct(productId);

        List<ProductIngredient> productIngredients = productIngredientRepository.findAllByProduct(product);
        List<Long> ingredientIds =
                productIngredients.stream().map(ProductIngredient::getIngredientId).toList();
        Map<Long, String> ingredientNames = ingredientService.getNamesByIds(ingredientIds);
        List<ProductIngredientResponse> ingredients = productIngredients.stream()
                .map(pi -> new ProductIngredientResponse(
                        pi.getId(),
                        pi.getIngredientId(),
                        ingredientNames.get(pi.getIngredientId()),
                        pi.getDisplayOrder()))
                .toList();

        NutritionResponse nutrition =
                nutritionRepository.findById(productId).map(NutritionResponse::from).orElse(null);

        return ProductDetailResponse.from(product, ingredients, nutrition);
    }

    @Transactional
    @CacheEvict(cacheNames = {CacheConfig.PRODUCT_CATEGORIES, CacheConfig.PRODUCT_SEARCH}, allEntries = true)
    public ProductSummaryResponse update(Long productId, ProductUpdateRequest request) {
        Product product = getProduct(productId);
        String barcode = Product.normalizeBarcode(request.barcode());
        if (barcode != null
                && !barcode.equals(product.getBarcode())
                && productRepository.existsByBarcode(barcode)) {
            throw new BusinessException(ErrorCode.DUPLICATE_RESOURCE, "이미 등록된 바코드입니다.");
        }
        // 식별자(이름·제조사·바코드 유무)가 바뀔 때만 확인한다 — 이미 중복으로 들어와 있는 옛 데이터도
        // 카테고리·이미지 같은 다른 필드는 고칠 수 있어야 한다.
        boolean identityChanged = !request.name().equals(product.getName())
                || !request.manufacturer().equals(product.getManufacturer())
                || product.getBarcode() != null;
        if (barcode == null
                && identityChanged
                && productRepository.existsByNameAndManufacturerAndBarcodeIsNullAndIdNot(
                        request.name(), request.manufacturer(), productId)) {
            throw new BusinessException(ErrorCode.DUPLICATE_RESOURCE, DUPLICATE_NAME_MANUFACTURER_MESSAGE);
        }
        product.update(
                barcode,
                request.name(),
                request.manufacturer(),
                request.brand(),
                request.category(),
                request.imageUrl(),
                request.recommendedAgeMonth());
        return ProductSummaryResponse.from(product);
    }

    Product getProduct(Long productId) {
        return productRepository
                .findById(productId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ENTITY_NOT_FOUND, "제품을 찾을 수 없습니다."));
    }
}
