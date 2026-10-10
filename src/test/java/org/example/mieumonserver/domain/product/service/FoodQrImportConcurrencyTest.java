package org.example.mieumonserver.domain.product.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.domain.product.dto.response.ProductSummaryResponse;
import org.example.mieumonserver.domain.product.entity.Product;
import org.example.mieumonserver.domain.product.entity.ProductSource;
import org.example.mieumonserver.domain.product.repository.ProductRepository;
import org.example.mieumonserver.global.foodqr.FoodQrClient;
import org.example.mieumonserver.global.foodqr.FoodQrProduct;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * 같은 바코드를 두 요청이 거의 동시에 임포트해 이 요청이 저장 경쟁에서 진 경우를 재현한다 — 먼저
 * 저장된 행을 미리 넣어두고 임포트를 호출한다. 유니크 위반이 트랜잭션 경계 밖으로 다른 예외
 * ({@code UnexpectedRollbackException})로 새지 않는지까지 봐야 해서 클래스 레벨 {@code @Transactional}을
 * 달지 않는다.
 */
@SpringBootTest
class FoodQrImportConcurrencyTest {

    private static final String BARCODE = "8800000000001";

    @Autowired
    private FoodQrImportService foodQrImportService;

    @Autowired
    private ProductService productService;

    @Autowired
    private ProductRepository productRepository;

    @MockitoBean
    private FoodQrClient foodQrClient;

    @AfterEach
    void tearDown() {
        productRepository.findByBarcode(BARCODE).ifPresent(productRepository::delete);
    }

    @Test
    void 같은_바코드가_먼저_저장됐으면_예외_없이_빈_값으로_폴백한다() {
        productRepository.save(Product.builder()
                .barcode(BARCODE)
                .name("먼저 저장된 제품")
                .manufacturer("제조사")
                .source(ProductSource.MFDS_API)
                .build());
        when(foodQrClient.findByBarcode(BARCODE)).thenReturn(Optional.of(foodQrProduct()));

        Optional<ProductSummaryResponse> imported = foodQrImportService.importByBarcode(BARCODE);

        assertThat(imported).isEmpty();
    }

    @Test
    void 자체_DB에_없는_바코드는_임포트해서_목록으로_돌려준다() {
        when(foodQrClient.findByBarcode(BARCODE)).thenReturn(Optional.of(foodQrProduct()));

        List<ProductSummaryResponse> result = productService.list(null, BARCODE, null, 0, 20).items();

        assertThat(result).hasSize(1);
        assertThat(productRepository.findByBarcode(BARCODE)).isPresent();
    }

    private FoodQrProduct foodQrProduct() {
        return new FoodQrProduct("푸드QR 제품", "제조사", null, "ext-1", "", List.of(), List.of(), null, null, null);
    }
}
