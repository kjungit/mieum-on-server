package org.example.mieumonserver.domain.product.repository;

import static org.assertj.core.api.Assertions.assertThat;

import org.example.mieumonserver.domain.product.entity.Product;
import org.example.mieumonserver.domain.product.entity.ProductSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

@DataJpaTest
class ProductRepositoryTest {

    @Autowired
    private ProductRepository productRepository;

    private Product productOf(String name, String category) {
        return Product.builder()
                .name(name)
                .manufacturer("제조사")
                .category(category)
                .source(ProductSource.SELF)
                .build();
    }

    /**
     * 공백만 있는 category는 ProductService.blankToNull이 "필터 없음"으로 보는 값과 기준을
     * 맞춰야 한다 — 그러지 않으면 목록엔 나오는데 그 값으로는 걸러지지 않는 카테고리가 생긴다.
     */
    @Test
    void 공백만_있는_카테고리는_목록에서_제외한다() {
        productRepository.save(productOf("과자", "과자"));
        productRepository.save(productOf("공백카테고리", "   "));
        productRepository.save(productOf("카테고리없음", null));

        var counts = productRepository.findCategoryCounts();

        assertThat(counts).hasSize(1);
        assertThat(counts.get(0).getCategory()).isEqualTo("과자");
    }

    @Test
    void 카테고리_검색은_대소문자를_가리지_않는다() {
        productRepository.save(productOf("이유식", "Snack"));

        assertThat(productRepository.search(null, "snack")).hasSize(1);
        assertThat(productRepository.search(null, "SNACK")).hasSize(1);
        assertThat(productRepository.search(null, "Snack")).hasSize(1);
    }

    @Test
    void 이름_제조사_중복_확인에서_자기_자신은_제외한다() {
        Product saved = productRepository.save(productOf("쌀과자", "과자"));

        assertThat(productRepository.existsByNameAndManufacturer("쌀과자", "제조사")).isTrue();
        assertThat(productRepository.existsByNameAndManufacturerAndIdNot("쌀과자", "제조사", saved.getId()))
                .isFalse();
        assertThat(productRepository.existsByNameAndManufacturer("쌀과자", "다른제조사")).isFalse();
    }
}
