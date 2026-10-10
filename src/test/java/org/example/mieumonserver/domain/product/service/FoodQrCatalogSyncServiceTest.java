package org.example.mieumonserver.domain.product.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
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
import org.example.mieumonserver.domain.product.service.FoodQrCatalogSyncService.SyncResult;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.example.mieumonserver.global.foodqr.FoodQrCatalogItem;
import org.example.mieumonserver.global.foodqr.FoodQrClient;
import org.example.mieumonserver.global.foodqr.FoodQrNutrient;
import org.example.mieumonserver.global.foodqr.FoodQrProduct;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * 동기화 서비스는 트랜잭션 없이(NOT_SUPPORTED) 돌고 제품마다 writer 트랜잭션으로 커밋한다. 테스트 트랜잭션으로
 * 감싸면 미리 넣은 픽스처가 서비스에 보이지 않으므로 클래스 레벨 {@code @Transactional} 없이 직접 정리한다.
 */
@SpringBootTest
class FoodQrCatalogSyncServiceTest {

    private static final String CATALOG_BARCODE = "08801045121086";
    private static final String BARCODE = "8801045121086";
    private static final LocalDate OLD = LocalDate.of(2025, 12, 17);
    private static final LocalDate NEW = LocalDate.of(2026, 10, 8);

    @Autowired
    private FoodQrCatalogSyncService syncService;

    @Autowired
    private ProductService productService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private ProductIngredientRepository productIngredientRepository;

    @Autowired
    private NutritionRepository nutritionRepository;

    @MockitoBean
    private FoodQrClient foodQrClient;

    @MockitoBean
    private IngredientService ingredientService;

    private final List<String> barcodesToCleanUp = new ArrayList<>(List.of(BARCODE));

    @BeforeEach
    void setUp() {
        when(ingredientService.ingredientIdLookup()).thenReturn(Map.of("설탕", 1L, "고추장", 2L, "대두", 3L));
    }

    @AfterEach
    void tearDown() {
        productRepository.findAllByBarcodeIn(barcodesToCleanUp).forEach(product -> {
            productIngredientRepository.deleteAll(productIngredientRepository.findAllByProduct(product));
            nutritionRepository.findById(product.getId()).ifPresent(nutritionRepository::delete);
            productRepository.delete(product);
        });
    }

    @Test
    void 자체_DB에_없는_제품은_상세까지_받아_저장하고_제품명_일부로_검색된다() {
        when(foodQrClient.listCatalog()).thenReturn(List.of(catalogItem(CATALOG_BARCODE, NEW)));
        when(foodQrClient.findByBarcode(BARCODE)).thenReturn(Optional.of(detail("오늘밥상 파채양념", "설탕, 고추장", NEW)));

        SyncResult result = syncService.sync(100);

        assertThat(result.imported()).isEqualTo(1);
        Product saved = productRepository.findByBarcode(BARCODE).orElseThrow();
        assertThat(saved.getSource()).isEqualTo(ProductSource.MFDS_API);
        assertThat(saved.getExternalModifiedOn()).isEqualTo(NEW);
        assertThat(productIngredientRepository.findAllByProduct(saved)).hasSize(2);
        assertThat(nutritionRepository.findById(saved.getId())).isPresent();
        assertThat(productService.list("파채", null, null, 0, 20).items())
                .extracting(ProductSummaryResponse::name)
                .contains("오늘밥상 파채양념");
    }

    @Test
    void 푸드QR_수정일이_같으면_상세를_다시_받지_않는다() {
        saveMfdsProduct("오늘밥상 파채양념", NEW);
        when(foodQrClient.listCatalog()).thenReturn(List.of(catalogItem(CATALOG_BARCODE, NEW)));

        SyncResult result = syncService.sync(100);

        assertThat(result.outdated()).isZero();
        assertThat(result.missing()).isZero();
        verify(foodQrClient, never()).findByBarcode(any());
    }

    @Test
    void 푸드QR_쪽이_더_새로우면_기본정보_원재료_영양정보를_바꾼다() {
        Product existing = saveMfdsProduct("옛 이름", OLD);
        productIngredientRepository.save(ProductIngredient.builder()
                .product(existing)
                .ingredientId(3L)
                .displayOrder(0)
                .build());
        nutritionRepository.save(Nutrition.builder()
                .product(existing)
                .basis(NutritionBasis.PER_TOTAL)
                .calories(999)
                .build());
        when(foodQrClient.listCatalog()).thenReturn(List.of(catalogItem(CATALOG_BARCODE, NEW)));
        when(foodQrClient.findByBarcode(BARCODE)).thenReturn(Optional.of(detail("새 이름", "설탕, 고추장", NEW)));

        SyncResult result = syncService.sync(100);

        assertThat(result.refreshed()).isEqualTo(1);
        Product refreshed = productRepository.findById(existing.getId()).orElseThrow();
        assertThat(refreshed.getName()).isEqualTo("새 이름");
        assertThat(refreshed.getExternalModifiedOn()).isEqualTo(NEW);
        assertThat(productIngredientRepository.findAllByProduct(refreshed))
                .extracting(ProductIngredient::getIngredientId)
                .containsExactly(1L, 2L);
        assertThat(nutritionRepository.findById(existing.getId()).orElseThrow().getCalories()).isEqualTo(235);
    }

    @Test
    void 직접_등록한_제품은_바코드가_같아도_덮어쓰지_않는다() {
        productRepository.save(Product.builder()
                .barcode(BARCODE)
                .name("직접 등록한 제품")
                .manufacturer("제조사")
                .source(ProductSource.SELF)
                .build());
        when(foodQrClient.listCatalog()).thenReturn(List.of(catalogItem(CATALOG_BARCODE, NEW)));

        syncService.sync(100);

        verify(foodQrClient, never()).findByBarcode(any());
        assertThat(productRepository.findByBarcode(BARCODE).orElseThrow().getName()).isEqualTo("직접 등록한 제품");
    }

    @Test
    void 같은_제품이_버전별로_여러_행이면_한_번만_받고_가장_최근_수정일을_쓴다() {
        when(foodQrClient.listCatalog())
                .thenReturn(List.of(catalogItem(CATALOG_BARCODE, OLD), catalogItem(CATALOG_BARCODE, NEW)));
        when(foodQrClient.findByBarcode(BARCODE)).thenReturn(Optional.of(detail("제품", "설탕", null)));

        SyncResult result = syncService.sync(100);

        assertThat(result.catalogSize()).isEqualTo(1);
        verify(foodQrClient, times(1)).findByBarcode(BARCODE);
    }

    @Test
    void 한_번에_받는_제품_수를_넘으면_나머지는_다음_실행으로_미룬다() {
        List<String> barcodes = List.of("8800000000011", "8800000000012", "8800000000013");
        barcodesToCleanUp.addAll(barcodes);
        when(foodQrClient.listCatalog())
                .thenReturn(barcodes.stream().map(b -> catalogItem("0" + b, NEW)).toList());
        when(foodQrClient.findByBarcode(any())).thenReturn(Optional.of(detail("제품", "설탕", NEW)));

        SyncResult result = syncService.sync(2);

        assertThat(result.imported()).isEqualTo(2);
        assertThat(result.remaining()).isEqualTo(1);
        assertThat(productRepository.findAllByBarcodeIn(barcodes)).hasSize(2);
    }

    @Test
    void 상세_조회가_연달아_실패하면_이번_실행을_멈춘다() {
        List<String> barcodes = List.of(
                "8800000000021", "8800000000022", "8800000000023", "8800000000024",
                "8800000000025", "8800000000026", "8800000000027");
        when(foodQrClient.listCatalog()).thenReturn(barcodes.stream().map(b -> catalogItem(b, NEW)).toList());
        when(foodQrClient.findByBarcode(any()))
                .thenThrow(new BusinessException(ErrorCode.EXTERNAL_API_UNAVAILABLE, "푸드QR 조회에 실패했습니다."));

        SyncResult result = syncService.sync(100);

        assertThat(result.failed()).isEqualTo(5);
        assertThat(result.remaining()).isEqualTo(2);
        verify(foodQrClient, times(5)).findByBarcode(any());
    }

    private Product saveMfdsProduct(String name, LocalDate modifiedOn) {
        return productRepository.save(Product.builder()
                .barcode(BARCODE)
                .name(name)
                .manufacturer("주식회사 오뚜기")
                .source(ProductSource.MFDS_API)
                .externalModifiedOn(modifiedOn)
                .build());
    }

    private FoodQrCatalogItem catalogItem(String barcode, LocalDate modifiedOn) {
        return new FoodQrCatalogItem(barcode, "제품", "제조사", "소스", modifiedOn);
    }

    private FoodQrProduct detail(String name, String rawIngredients, LocalDate modifiedOn) {
        return new FoodQrProduct(
                name,
                "주식회사 오뚜기",
                "소스",
                "197202880024061",
                rawIngredients,
                List.of(),
                List.of(new FoodQrNutrient("열량", BigDecimal.valueOf(235), "kcal")),
                BigDecimal.valueOf(90),
                "g",
                modifiedOn);
    }
}
