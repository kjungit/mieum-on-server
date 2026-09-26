package org.example.mieumonserver.domain.product.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;
import org.example.mieumonserver.domain.product.dto.request.NutritionUpsertRequest;
import org.example.mieumonserver.domain.product.dto.response.NutritionResponse;
import org.example.mieumonserver.domain.product.entity.Nutrition;
import org.example.mieumonserver.domain.product.entity.NutritionBasis;
import org.example.mieumonserver.domain.product.entity.Product;
import org.example.mieumonserver.domain.product.entity.ProductSource;
import org.example.mieumonserver.domain.product.repository.NutritionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class NutritionServiceTest {

    @Mock
    private ProductService productService;

    @Mock
    private NutritionRepository nutritionRepository;

    private NutritionService nutritionService;

    @BeforeEach
    void setUp() {
        nutritionService = new NutritionService(productService, nutritionRepository);
    }

    @Test
    void 영양정보가_없으면_새로_생성한다() {
        Product product = productOf(1L);
        when(productService.getProduct(1L)).thenReturn(product);
        when(nutritionRepository.findById(1L)).thenReturn(Optional.empty());
        when(nutritionRepository.save(any(Nutrition.class))).thenAnswer(invocation -> invocation.getArgument(0));
        NutritionUpsertRequest request = new NutritionUpsertRequest(
                NutritionBasis.PER_100G, 100, BigDecimal.TEN, BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE,
                BigDecimal.ONE);

        NutritionResponse response = nutritionService.upsert(1L, request);

        assertThat(response.basis()).isEqualTo(NutritionBasis.PER_100G);
        assertThat(response.calories()).isEqualTo(100);
    }

    @Test
    void 영양정보가_있으면_값을_갱신한다() {
        Product product = productOf(1L);
        Nutrition existing = Nutrition.builder()
                .product(product)
                .basis(NutritionBasis.PER_100G)
                .calories(50)
                .build();
        when(productService.getProduct(1L)).thenReturn(product);
        when(nutritionRepository.findById(1L)).thenReturn(Optional.of(existing));
        NutritionUpsertRequest request =
                new NutritionUpsertRequest(NutritionBasis.PER_SERVING, 200, null, null, null, null, null);

        NutritionResponse response = nutritionService.upsert(1L, request);

        assertThat(response.basis()).isEqualTo(NutritionBasis.PER_SERVING);
        assertThat(response.calories()).isEqualTo(200);
        verify(nutritionRepository, never()).save(any());
    }

    /**
     * 푸드QR로 먼저 들어온 PER_TOTAL 데이터를 관리자가 수동 입력으로 덮어쓰는 경우를
     * 재현한다 — NutritionUpsertRequest는 total_content를 애초에 받지 않으므로, 수정 후에는
     * 이전 값이 남지 않고 비워져야 한다.
     */
    @Test
    void 수동_수정_시_기존_PER_TOTAL_잔여값을_비운다() {
        Product product = productOf(1L);
        Nutrition existing = Nutrition.builder()
                .product(product)
                .basis(NutritionBasis.PER_TOTAL)
                .calories(235)
                .totalContent(BigDecimal.valueOf(90))
                .totalContentUnit("g")
                .build();
        when(productService.getProduct(1L)).thenReturn(product);
        when(nutritionRepository.findById(1L)).thenReturn(Optional.of(existing));
        NutritionUpsertRequest request =
                new NutritionUpsertRequest(NutritionBasis.PER_100G, 100, null, null, null, null, null);

        NutritionResponse response = nutritionService.upsert(1L, request);

        assertThat(response.basis()).isEqualTo(NutritionBasis.PER_100G);
        assertThat(response.totalContent()).isNull();
        assertThat(response.totalContentUnit()).isNull();
    }

    private Product productOf(Long id) {
        Product product = Product.builder()
                .name("제품")
                .manufacturer("제조사")
                .source(ProductSource.SELF)
                .build();
        ReflectionTestUtils.setField(product, "id", id);
        return product;
    }
}
