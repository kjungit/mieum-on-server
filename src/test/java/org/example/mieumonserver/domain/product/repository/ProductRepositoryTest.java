package org.example.mieumonserver.domain.product.repository;

import static org.assertj.core.api.Assertions.assertThat;

import org.example.mieumonserver.domain.product.entity.Product;
import org.example.mieumonserver.domain.product.entity.ProductSource;
import org.example.mieumonserver.global.config.JpaAuditingConfig;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;

/**
 * 검색 쿼리는 DB마다 파라미터 타입 추론이 달라 H2에서만 돌리면 PostgreSQL 전용 오류를 놓친다.
 * 설정된 datasource를 그대로 쓰게 해서, CI(PostgreSQL 서비스 컨테이너)에서는 실제 PostgreSQL로 검증한다.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(JpaAuditingConfig.class)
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

        assertThat(productRepository.search(null, "snack", PageRequest.of(0, 20)).getContent()).hasSize(1);
        assertThat(productRepository.search(null, "SNACK", PageRequest.of(0, 20)).getContent()).hasSize(1);
        assertThat(productRepository.search(null, "Snack", PageRequest.of(0, 20)).getContent()).hasSize(1);
    }

    /** 카테고리를 비운 키워드 검색이 PostgreSQL에서 {@code lower(bytea)}로 실패하던 경우다(CI가 PostgreSQL로 돌린다). */
    @Test
    void 키워드만으로_제품명_일부를_검색한다() {
        productRepository.save(productOf("오늘밥상 파채양념", "소스"));

        assertThat(productRepository.search("파채", null, PageRequest.of(0, 20)).getContent()).hasSize(1);
        assertThat(productRepository.search(null, null, PageRequest.of(0, 20)).getContent()).hasSize(1);
    }

    @Test
    void 검색은_이름순으로_한_페이지씩_나누고_다음_페이지가_있는지_알려준다() {
        productRepository.save(productOf("다 과자", "과자"));
        productRepository.save(productOf("가 과자", "과자"));
        productRepository.save(productOf("나 과자", "과자"));

        var first = productRepository.search("과자", null, PageRequest.of(0, 2, Sort.by("name", "id")));
        var second = productRepository.search("과자", null, PageRequest.of(1, 2, Sort.by("name", "id")));

        assertThat(first.getContent()).extracting(Product::getName).containsExactly("가 과자", "나 과자");
        assertThat(first.hasNext()).isTrue();
        assertThat(second.getContent()).extracting(Product::getName).containsExactly("다 과자");
        assertThat(second.hasNext()).isFalse();
    }

    @Test
    void 키워드만으로_검색할_수_있다() {
        productRepository.save(productOf("사과 쌀과자", "간식"));
        productRepository.save(productOf("배 주스", "음료"));

        assertThat(productRepository.search("사과", null, PageRequest.of(0, 20)).getContent()).extracting(Product::getName).containsExactly("사과 쌀과자");
    }

    @Test
    void 조건이_없으면_전체를_반환한다() {
        productRepository.save(productOf("사과 쌀과자", "간식"));
        productRepository.save(productOf("배 주스", "음료"));

        assertThat(productRepository.search(null, null, PageRequest.of(0, 20)).getContent()).hasSize(2);
    }

    @Test
    void 키워드만으로_검색할_수_있다() {
        productRepository.save(productOf("사과 쌀과자", "간식"));
        productRepository.save(productOf("배 주스", "음료"));

        assertThat(productRepository.search("사과", null)).extracting(Product::getName).containsExactly("사과 쌀과자");
    }

    @Test
    void 조건이_없으면_전체를_반환한다() {
        productRepository.save(productOf("사과 쌀과자", "간식"));
        productRepository.save(productOf("배 주스", "음료"));

        assertThat(productRepository.search(null, null)).hasSize(2);
    }

    @Test
    void 이름_제조사_중복은_바코드_없는_제품끼리만_보고_자기_자신은_제외한다() {
        Product noBarcode = productRepository.save(productOf("쌀과자", "과자"));
        productRepository.save(Product.builder()
                .barcode("8800000000099")
                .name("현미과자")
                .manufacturer("제조사")
                .source(ProductSource.SELF)
                .build());

        assertThat(productRepository.existsByNameAndManufacturerAndBarcodeIsNull("쌀과자", "제조사")).isTrue();
        assertThat(productRepository.existsByNameAndManufacturerAndBarcodeIsNullAndIdNot("쌀과자", "제조사", noBarcode.getId()))
                .isFalse();
        // 바코드 있는 제품은 바코드로 식별하므로 이름·제조사가 같아도 중복으로 보지 않는다.
        assertThat(productRepository.existsByNameAndManufacturerAndBarcodeIsNull("현미과자", "제조사")).isFalse();
    }
}
