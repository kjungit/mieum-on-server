package org.example.mieumonserver.domain.product.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.domain.ingredient.repository.IngredientAliasRepository;
import org.example.mieumonserver.domain.ingredient.repository.IngredientRepository;
import org.example.mieumonserver.domain.ingredient.service.IngredientService;
import org.example.mieumonserver.domain.product.dto.request.ProductCreateRequest;
import org.example.mieumonserver.domain.product.dto.request.ProductUpdateRequest;
import org.example.mieumonserver.domain.product.dto.response.ProductDetailResponse;
import org.example.mieumonserver.domain.product.dto.response.ProductSummaryResponse;
import org.example.mieumonserver.domain.product.entity.Product;
import org.example.mieumonserver.domain.product.entity.ProductSource;
import org.example.mieumonserver.domain.product.repository.NutritionRepository;
import org.example.mieumonserver.domain.product.repository.ProductIngredientRepository;
import org.example.mieumonserver.domain.product.repository.ProductRepository;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private ProductIngredientRepository productIngredientRepository;

    @Mock
    private NutritionRepository nutritionRepository;

    @Mock
    private IngredientRepository ingredientRepository;

    @Mock
    private IngredientAliasRepository ingredientAliasRepository;

    @Mock
    private FoodQrImportService foodQrImportService;

    private ProductService productService;

    @BeforeEach
    void setUp() {
        productService = new ProductService(
                productRepository,
                productIngredientRepository,
                nutritionRepository,
                new IngredientService(ingredientRepository, ingredientAliasRepository),
                foodQrImportService,
                new ProductSearchReader(productRepository));
    }

    @Test
    void 제품을_등록할_수_있다() {
        ProductCreateRequest request =
                new ProductCreateRequest("8801234567890", "아기 과자", "제조사", null, null, null, 12);
        when(productRepository.existsByBarcode("8801234567890")).thenReturn(false);
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> {
            Product saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 1L);
            return saved;
        });

        ProductSummaryResponse response = productService.create(request);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.name()).isEqualTo("아기 과자");
    }

    /** 바코드가 없으면 바코드 중복은 볼 게 없고, 대신 (name, manufacturer)로 식별한다(기획서 v1 §11.1 이슈#7). */
    @Test
    void 바코드가_없으면_바코드_중복_검사_없이_이름_제조사로_확인하고_등록한다() {
        ProductCreateRequest request = new ProductCreateRequest(null, "소분제품", "제조사", null, null, null, null);
        when(productRepository.existsByNameAndManufacturerAndBarcodeIsNull("소분제품", "제조사")).thenReturn(false);
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> {
            Product saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 1L);
            return saved;
        });

        ProductSummaryResponse response = productService.create(request);

        assertThat(response.barcode()).isNull();
        verify(productRepository, never()).existsByBarcode(any());
    }

    @Test
    void 바코드_없이_같은_이름_제조사의_제품이_있으면_생성에_실패한다() {
        ProductCreateRequest request = new ProductCreateRequest(null, "소분제품", "제조사", null, null, null, null);
        when(productRepository.existsByNameAndManufacturerAndBarcodeIsNull("소분제품", "제조사")).thenReturn(true);

        assertThatThrownBy(() -> productService.create(request))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.DUPLICATE_RESOURCE);
        verify(productRepository, never()).save(any());
    }

    @Test
    void 바코드가_있으면_이름_제조사가_같아도_등록한다() {
        ProductCreateRequest request =
                new ProductCreateRequest("8801234567890", "소분제품", "제조사", null, null, null, null);
        when(productRepository.existsByBarcode("8801234567890")).thenReturn(false);
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));

        productService.create(request);

        verify(productRepository, never()).existsByNameAndManufacturerAndBarcodeIsNull(any(), any());
    }

    @Test
    void 빈_문자열_바코드는_바코드_없는_제품으로_보고_이름_제조사로_확인한다() {
        ProductCreateRequest request = new ProductCreateRequest("  ", "소분제품", "제조사", null, null, null, null);
        when(productRepository.existsByNameAndManufacturerAndBarcodeIsNull("소분제품", "제조사")).thenReturn(false);
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ProductSummaryResponse response = productService.create(request);

        assertThat(response.barcode()).isNull();
        verify(productRepository, never()).existsByBarcode(any());
    }

    /** 이미 중복으로 들어와 있는 옛 데이터도 이름·제조사를 안 바꾸는 수정(카테고리 등)은 할 수 있어야 한다. */
    @Test
    void 이름_제조사를_바꾸지_않는_수정은_중복_확인을_하지_않는다() {
        Product product = productOf(1L, "아기 과자", null);
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));
        ProductUpdateRequest request = new ProductUpdateRequest(null, "아기 과자", "제조사", null, "과자", null, null);

        ProductSummaryResponse response = productService.update(1L, request);

        assertThat(response.category()).isEqualTo("과자");
        verify(productRepository, never()).existsByNameAndManufacturerAndBarcodeIsNullAndIdNot(any(), any(), any());
    }

    @Test
    void 바코드를_지우는_수정은_이름_제조사_중복을_확인한다() {
        Product product = productOf(1L, "아기 과자", "8801234567890");
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));
        when(productRepository.existsByNameAndManufacturerAndBarcodeIsNullAndIdNot("아기 과자", "제조사", 1L))
                .thenReturn(true);
        ProductUpdateRequest request = new ProductUpdateRequest(null, "아기 과자", "제조사", null, null, null, null);

        assertThatThrownBy(() -> productService.update(1L, request))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.DUPLICATE_RESOURCE);
    }

    @Test
    void 바코드_없는_제품을_다른_제품과_같은_이름_제조사로_수정할_수_없다() {
        Product product = productOf(1L, "아기 과자", null);
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));
        when(productRepository.existsByNameAndManufacturerAndBarcodeIsNullAndIdNot("다른 과자", "제조사", 1L)).thenReturn(true);
        ProductUpdateRequest request = new ProductUpdateRequest(null, "다른 과자", "제조사", null, null, null, null);

        assertThatThrownBy(() -> productService.update(1L, request))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.DUPLICATE_RESOURCE);
    }

    @Test
    void 이미_등록된_바코드면_생성에_실패한다() {
        when(productRepository.existsByBarcode("8801234567890")).thenReturn(true);

        assertThatThrownBy(() -> productService.create(
                        new ProductCreateRequest("8801234567890", "제품", "제조사", null, null, null, null)))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.DUPLICATE_RESOURCE);
    }

    @Test
    void 존재하지_않는_제품_상세_조회는_실패한다() {
        when(productRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.getDetail(1L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.ENTITY_NOT_FOUND);
    }

    @Test
    void 제품_상세는_원재료가_없어도_영양정보_없이_조회된다() {
        Product product = productOf(1L, "아기 과자", null);
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));
        when(productIngredientRepository.findAllByProduct(product)).thenReturn(List.of());
        when(nutritionRepository.findById(1L)).thenReturn(Optional.empty());

        ProductDetailResponse response = productService.getDetail(1L);

        assertThat(response.ingredients()).isEmpty();
        assertThat(response.nutrition()).isNull();
    }

    @Test
    void 바코드를_바꾸지_않으면_중복_검사를_하지_않는다() {
        Product product = productOf(1L, "아기 과자", "8801234567890");
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));
        ProductUpdateRequest request =
                new ProductUpdateRequest("8801234567890", "수정된 이름", "제조사", null, null, null, null);

        ProductSummaryResponse response = productService.update(1L, request);

        assertThat(response.name()).isEqualTo("수정된 이름");
    }

    @Test
    void 다른_제품이_이미_쓰는_바코드로_변경할_수_없다() {
        Product product = productOf(1L, "아기 과자", "8801234567890");
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));
        when(productRepository.existsByBarcode("9999999999999")).thenReturn(true);
        ProductUpdateRequest request =
                new ProductUpdateRequest("9999999999999", "아기 과자", "제조사", null, null, null, null);

        assertThatThrownBy(() -> productService.update(1L, request))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.DUPLICATE_RESOURCE);
    }

    @Test
    void 바코드가_자체_DB에_있으면_푸드QR을_호출하지_않는다() {
        Product product = productOf(1L, "아기 과자", "8801234567890");
        when(productRepository.findByBarcode("8801234567890")).thenReturn(Optional.of(product));

        List<ProductSummaryResponse> result = productService.list(null, "8801234567890", null, 0, 20).items();

        assertThat(result).hasSize(1);
        verify(foodQrImportService, never()).importByBarcode(any());
    }

    /** 카탈로그 동기화로 들어온 제품은 13자리로 저장돼 있다 — 0을 채운 14자리로 검색해도 찾아야 한다. */
    @Test
    void 바코드_앞의_0을_떼고_찾는다() {
        Product product = productOf(1L, "아기 과자", "8801234567890");
        when(productRepository.findByBarcode("8801234567890")).thenReturn(Optional.of(product));

        List<ProductSummaryResponse> result = productService.list(null, "08801234567890", null, 0, 20).items();

        assertThat(result).hasSize(1);
        verify(foodQrImportService, never()).importByBarcode(any());
    }

    @Test
    void 바코드가_자체_DB에_없으면_푸드QR로_조회해서_반환한다() {
        when(productRepository.findByBarcode("9990000000000")).thenReturn(Optional.empty());
        Product imported = productOf(2L, "외부 제품", "9990000000000");
        when(foodQrImportService.importByBarcode("9990000000000"))
                .thenReturn(Optional.of(ProductSummaryResponse.from(imported)));

        List<ProductSummaryResponse> result = productService.list(null, "9990000000000", null, 0, 20).items();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).name()).isEqualTo("외부 제품");
    }

    @Test
    void 푸드QR_조회도_실패하면_빈_리스트를_반환한다() {
        when(productRepository.findByBarcode("9990000000001")).thenReturn(Optional.empty());
        when(foodQrImportService.importByBarcode("9990000000001")).thenReturn(Optional.empty());

        List<ProductSummaryResponse> result = productService.list(null, "9990000000001", null, 0, 20).items();

        assertThat(result).isEmpty();
    }

    @Test
    void 같은_카테고리의_다른_제품_id를_조회한다() {
        Product other = productOf(2L, "다른 과자", null);
        when(productRepository.findByCategoryAndIdNot("과자", 1L, PageRequest.of(0, 20)))
                .thenReturn(List.of(other));

        List<Long> ids = productService.findSameCategoryProductIds("과자", 1L, 20);

        assertThat(ids).containsExactly(2L);
    }

    private Product productOf(Long id, String name, String barcode) {
        Product product = Product.builder()
                .barcode(barcode)
                .name(name)
                .manufacturer("제조사")
                .source(ProductSource.SELF)
                .build();
        ReflectionTestUtils.setField(product, "id", id);
        return product;
    }
}
