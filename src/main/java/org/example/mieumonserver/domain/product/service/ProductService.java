package org.example.mieumonserver.domain.product.service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.example.mieumonserver.domain.ingredient.entity.Ingredient;
import org.example.mieumonserver.domain.ingredient.repository.IngredientRepository;
import org.example.mieumonserver.domain.product.dto.request.ProductCreateRequest;
import org.example.mieumonserver.domain.product.dto.request.ProductUpdateRequest;
import org.example.mieumonserver.domain.product.dto.response.NutritionResponse;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ProductService {

    private final ProductRepository productRepository;
    private final ProductIngredientRepository productIngredientRepository;
    private final NutritionRepository nutritionRepository;
    private final IngredientRepository ingredientRepository;
    private final FoodQrImportService foodQrImportService;

    public ProductService(
            ProductRepository productRepository,
            ProductIngredientRepository productIngredientRepository,
            NutritionRepository nutritionRepository,
            IngredientRepository ingredientRepository,
            FoodQrImportService foodQrImportService) {
        this.productRepository = productRepository;
        this.productIngredientRepository = productIngredientRepository;
        this.nutritionRepository = nutritionRepository;
        this.ingredientRepository = ingredientRepository;
        this.foodQrImportService = foodQrImportService;
    }

    @Transactional
    public ProductSummaryResponse create(ProductCreateRequest request) {
        if (request.barcode() != null && productRepository.existsByBarcode(request.barcode())) {
            throw new BusinessException(ErrorCode.DUPLICATE_RESOURCE, "이미 등록된 바코드입니다.");
        }
        Product product = Product.builder()
                .barcode(request.barcode())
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

    public List<ProductSummaryResponse> list(String keyword, String barcode) {
        if (barcode != null && !barcode.isBlank()) {
            // 자체 DB에 없으면 푸드QR API로 조회 후 캐싱한다 — 실패해도 예외를 올리지 않고
            // 기존 동작(빈 리스트)으로 폴백한다 (FoodQrImportService 참고).
            return productRepository
                    .findByBarcode(barcode)
                    .map(product -> List.of(ProductSummaryResponse.from(product)))
                    .orElseGet(() -> foodQrImportService
                            .importByBarcode(barcode)
                            .map(List::of)
                            .orElseGet(List::of));
        }
        List<Product> products;
        if (keyword != null && !keyword.isBlank()) {
            products = productRepository.searchByKeyword(keyword);
        } else {
            products = productRepository.findAll();
        }
        return products.stream().map(ProductSummaryResponse::from).toList();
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
        Map<Long, String> ingredientNames = ingredientRepository.findAllById(ingredientIds).stream()
                .collect(Collectors.toMap(Ingredient::getId, Ingredient::getName));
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
    public ProductSummaryResponse update(Long productId, ProductUpdateRequest request) {
        Product product = getProduct(productId);
        if (request.barcode() != null
                && !request.barcode().equals(product.getBarcode())
                && productRepository.existsByBarcode(request.barcode())) {
            throw new BusinessException(ErrorCode.DUPLICATE_RESOURCE, "이미 등록된 바코드입니다.");
        }
        product.update(
                request.barcode(),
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
