package org.example.mieumonserver.domain.product.entity;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ProductTest {

    @Test
    void 푸드QR의_14자리_바코드와_스캐너의_13자리_바코드를_같은_값으로_맞춘다() {
        assertThat(Product.normalizeBarcode("08801045121086")).isEqualTo("8801045121086");
        assertThat(Product.normalizeBarcode("8801045121086")).isEqualTo("8801045121086");
        assertThat(Product.normalizeBarcode(" 8801045121086 ")).isEqualTo("8801045121086");
    }

    @Test
    void 빈_바코드는_바코드_없음이다() {
        assertThat(Product.normalizeBarcode(null)).isNull();
        assertThat(Product.normalizeBarcode("  ")).isNull();
    }

    @Test
    void 숫자가_아닌_바코드와_0으로만_된_바코드는_그대로_둔다() {
        assertThat(Product.normalizeBarcode("ABC-0123")).isEqualTo("ABC-0123");
        assertThat(Product.normalizeBarcode("0000")).isEqualTo("0000");
    }

    @Test
    void 저장할_때_바코드를_맞춘다() {
        Product product = Product.builder()
                .barcode("08801045121086")
                .name("제품")
                .manufacturer("제조사")
                .source(ProductSource.MFDS_API)
                .build();

        assertThat(product.getBarcode()).isEqualTo("8801045121086");
    }
}
