package org.example.mieumonserver.domain.product.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.domain.ingredient.repository.IngredientRepository;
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

    private ProductService productService;

    @BeforeEach
    void setUp() {
        productService = new ProductService(
                productRepository, productIngredientRepository, nutritionRepository, ingredientRepository);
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

    @Test
    void 바코드가_없으면_중복_검사를_하지_않는다() {
        ProductCreateRequest request = new ProductCreateRequest(null, "소분제품", "제조사", null, null, null, null);
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> {
            Product saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 1L);
            return saved;
        });

        ProductSummaryResponse response = productService.create(request);

        assertThat(response.barcode()).isNull();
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
