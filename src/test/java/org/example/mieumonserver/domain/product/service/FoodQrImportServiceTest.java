package org.example.mieumonserver.domain.product.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.example.mieumonserver.domain.ingredient.service.IngredientService;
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
import org.example.mieumonserver.global.exception.ErrorCode;
import org.example.mieumonserver.global.foodqr.FoodQrClient;
import org.example.mieumonserver.global.foodqr.FoodQrNutrient;
import org.example.mieumonserver.global.foodqr.FoodQrProduct;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class FoodQrImportServiceTest {

    @Mock
    private FoodQrClient foodQrClient;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private ProductIngredientRepository productIngredientRepository;

    @Mock
    private NutritionRepository nutritionRepository;

    @Mock
    private IngredientService ingredientService;

    private FoodQrImportService foodQrImportService;

    @BeforeEach
    void setUp() {
        foodQrImportService = new FoodQrImportService(
                foodQrClient,
                new FoodQrProductWriter(productRepository, productIngredientRepository, nutritionRepository),
                ingredientService);
    }

    @Test
    void 조회_결과를_제품_원재료_영양정보로_저장한다() {
        FoodQrProduct data = new FoodQrProduct(
                "오늘밥상 파채양념",
                "주식회사 오뚜기",
                "소스",
                "197202880024061",
                "설탕, 고추장, 미확인원재료",
                List.of("대두"),
                List.of(
                        new FoodQrNutrient("열량", BigDecimal.valueOf(235), "kcal"),
                        new FoodQrNutrient("나트륨", BigDecimal.valueOf(1270), "mg"),
                        new FoodQrNutrient("탄수화물", BigDecimal.valueOf(42), "g"),
                        new FoodQrNutrient("당류", BigDecimal.valueOf(30), "g"),
                        new FoodQrNutrient("지방", BigDecimal.valueOf(6), "g"),
                        new FoodQrNutrient("단백질", BigDecimal.valueOf(3), "g"),
                        new FoodQrNutrient("트랜스지방", BigDecimal.valueOf(0), "g")),
                BigDecimal.valueOf(90),
                "g",
                null);
        when(foodQrClient.findByBarcode("8801045121086")).thenReturn(Optional.of(data));
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> {
            Product saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 10L);
            return saved;
        });
        when(ingredientService.ingredientIdLookup()).thenReturn(Map.of("설탕", 1L, "고추장", 2L, "대두", 3L));

        Optional<ProductSummaryResponse> result = foodQrImportService.importByBarcode("8801045121086");

        assertThat(result).isPresent();
        assertThat(result.get().name()).isEqualTo("오늘밥상 파채양념");
        assertThat(result.get().manufacturer()).isEqualTo("주식회사 오뚜기");

        ArgumentCaptor<Product> productCaptor = ArgumentCaptor.forClass(Product.class);
        verify(productRepository).save(productCaptor.capture());
        assertThat(productCaptor.getValue().getSource()).isEqualTo(ProductSource.MFDS_API);
        assertThat(productCaptor.getValue().getExternalId()).isEqualTo("197202880024061");

        ArgumentCaptor<List<ProductIngredient>> ingredientsCaptor = ArgumentCaptor.forClass(List.class);
        verify(productIngredientRepository).saveAll(ingredientsCaptor.capture());
        assertThat(ingredientsCaptor.getValue()).hasSize(3);
        assertThat(ingredientsCaptor.getValue().stream().map(ProductIngredient::getIngredientId))
                .containsExactlyInAnyOrder(1L, 2L, 3L);

        ArgumentCaptor<Nutrition> nutritionCaptor = ArgumentCaptor.forClass(Nutrition.class);
        verify(nutritionRepository).save(nutritionCaptor.capture());
        Nutrition savedNutrition = nutritionCaptor.getValue();
        assertThat(savedNutrition.getBasis()).isEqualTo(NutritionBasis.PER_TOTAL);
        assertThat(savedNutrition.getTotalContent()).isEqualByComparingTo(BigDecimal.valueOf(90));
        assertThat(savedNutrition.getTotalContentUnit()).isEqualTo("g");
        assertThat(savedNutrition.getCalories()).isEqualTo(235);
        assertThat(savedNutrition.getSodium()).isEqualByComparingTo(BigDecimal.valueOf(1270));
        assertThat(savedNutrition.getCarbohydrate()).isEqualByComparingTo(BigDecimal.valueOf(42));
        assertThat(savedNutrition.getSugar()).isEqualByComparingTo(BigDecimal.valueOf(30));
        assertThat(savedNutrition.getFat()).isEqualByComparingTo(BigDecimal.valueOf(6));
        assertThat(savedNutrition.getProtein()).isEqualByComparingTo(BigDecimal.valueOf(3));
    }

    @Test
    void 조회_결과가_없으면_아무것도_저장하지_않는다() {
        when(foodQrClient.findByBarcode("0000000000000")).thenReturn(Optional.empty());

        Optional<ProductSummaryResponse> result = foodQrImportService.importByBarcode("0000000000000");

        assertThat(result).isEmpty();
        verify(productRepository, never()).save(any());
    }

    @Test
    void 외부_API_호출이_실패하면_예외_없이_빈값을_반환한다() {
        when(foodQrClient.findByBarcode("1111111111111"))
                .thenThrow(new BusinessException(ErrorCode.EXTERNAL_API_ERROR, "푸드QR 조회에 실패했습니다."));

        Optional<ProductSummaryResponse> result = foodQrImportService.importByBarcode("1111111111111");

        assertThat(result).isEmpty();
        verify(productRepository, never()).save(any());
    }

    /**
     * 아직 없던 같은 바코드를 두 요청이 거의 동시에 조회해, 둘 다 캐시 미스로 보고 같은
     * barcode로 저장을 시도하는 경우를 재현한다 — 진 쪽에서 500이 나면 안 되고 빈 값으로
     * 폴백해야 한다.
     */
    @Test
    void 동시에_같은_바코드를_임포트하면_예외_없이_빈값을_반환한다() {
        FoodQrProduct data = new FoodQrProduct(
                "제품", "제조사", "기타", "999", null, List.of(), List.of(), null, null, null);
        when(foodQrClient.findByBarcode("3333333333333")).thenReturn(Optional.of(data));
        when(productRepository.save(any(Product.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate barcode"));

        Optional<ProductSummaryResponse> result = foodQrImportService.importByBarcode("3333333333333");

        assertThat(result).isEmpty();
        verify(productIngredientRepository, never()).saveAll(any());
    }

    /**
     * 포털 API가 영양성분 항목 이름(nirwmtNm)을 비워서 내려주는 경우를 재현한다 — 이름이
     * null인 항목이 섞여도 Set.contains(null)에서 NPE가 나면 안 되고, 나머지 인식 가능한
     * 영양성분으로 저장을 계속해야 한다.
     */
    @Test
    void 영양성분_이름이_없는_항목이_섞여도_NPE_없이_나머지를_저장한다() {
        FoodQrProduct data = new FoodQrProduct(
                "테스트 제품",
                "테스트 제조사",
                "기타",
                "999",
                null,
                List.of(),
                List.of(
                        new FoodQrNutrient(null, BigDecimal.valueOf(1), "g"),
                        new FoodQrNutrient("열량", BigDecimal.valueOf(100), "kcal")),
                BigDecimal.valueOf(50),
                "g",
                null);
        when(foodQrClient.findByBarcode("2222222222222")).thenReturn(Optional.of(data));
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> {
            Product saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 11L);
            return saved;
        });

        Optional<ProductSummaryResponse> result = foodQrImportService.importByBarcode("2222222222222");

        assertThat(result).isPresent();
        ArgumentCaptor<Nutrition> nutritionCaptor = ArgumentCaptor.forClass(Nutrition.class);
        verify(nutritionRepository).save(nutritionCaptor.capture());
        assertThat(nutritionCaptor.getValue().getCalories()).isEqualTo(100);
    }
}
