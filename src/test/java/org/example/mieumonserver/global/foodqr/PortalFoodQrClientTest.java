package org.example.mieumonserver.global.foodqr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

class PortalFoodQrClientTest {

    private static final String BASE_URL = "https://foodqr.kr/openapi/service";

    private MockRestServiceServer server;
    private PortalFoodQrClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new PortalFoodQrClient(builder, BASE_URL, "test-access-key");
    }

    @Test
    void 목록_조회_결과가_없으면_빈값을_반환하고_추가_호출을_하지_않는다() {
        server.expect(requestTo(containsString("/qr1001/F001")))
                .andExpect(queryParam("brcdNo", "08801045121086"))
                .andExpect(queryParam("accessKey", "test-access-key"))
                .andRespond(withSuccess(
                        """
                        {"response":{"header":{"resultCode":"0000","resultMsg":"OK"},
                         "body":{"items":"","numOfRows":100,"pageNo":1,"totalCount":0}}}
                        """,
                        MediaType.APPLICATION_JSON));

        Optional<FoodQrProduct> result = client.findByBarcode("8801045121086");

        assertThat(result).isEmpty();
        server.verify();
    }

    @Test
    void 바코드는_14자리로_패딩해서_요청한다() {
        server.expect(requestTo(containsString("/qr1001/F001")))
                .andExpect(queryParam("brcdNo", "00000000012345"))
                .andRespond(withSuccess(
                        """
                        {"response":{"header":{"resultCode":"0000","resultMsg":"OK"},
                         "body":{"items":"","numOfRows":100,"pageNo":1,"totalCount":0}}}
                        """,
                        MediaType.APPLICATION_JSON));

        client.findByBarcode("12345");

        server.verify();
    }

    @Test
    void 단건_다건_빈값이_섞인_응답을_정상_파싱한다() {
        server.expect(requestTo(containsString("/qr1001/F001")))
                .andRespond(withSuccess(
                        """
                        {"response":{"header":{"resultCode":"0000","resultMsg":"OK"},
                         "body":{"items":{"item":{"prdctNm":"오늘밥상 파채양념","bzentyNm":"주식회사 오뚜기",
                         "foodTypeCdNm":"소스"}},"numOfRows":100,"pageNo":1,"totalCount":1}}}
                        """,
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo(containsString("/qr1007/F007")))
                .andRespond(withSuccess(
                        """
                        {"response":{"header":{"resultCode":"0000","resultMsg":"OK"},
                         "body":{"items":{"item":{"prvwCn":"<a href=\\"https://terms.naver.com/x\\"><span>설탕</span></a>,   고추장"}},
                         "numOfRows":100,"pageNo":1,"totalCount":1}}}
                        """,
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo(containsString("/qr1008/F008")))
                .andRespond(withSuccess(
                        """
                        {"response":{"header":{"resultCode":"0000","resultMsg":"OK"},
                         "body":{"items":{"item":[
                         {"nirwmtNm":"열량","cta":235,"igrdUcd":"kcal","ntrtnIndctTct":90,"ntrtnIndctTcd":"g",
                          "imrptNo":197202880024061},
                         {"nirwmtNm":"나트륨","cta":1270,"igrdUcd":"mg","ntrtnIndctTct":90,"ntrtnIndctTcd":"g",
                          "imrptNo":197202880024061}
                         ]},"numOfRows":100,"pageNo":1,"totalCount":2}}}
                        """,
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo(containsString("/qr1009/F009")))
                .andRespond(withSuccess(
                        """
                        {"response":{"header":{"resultCode":"0000","resultMsg":"OK"},
                         "body":{"items":{"item":[{"algCsgMtrNm":"대두"},{"algCsgMtrNm":"밀"}]},
                         "numOfRows":100,"pageNo":1,"totalCount":2}}}
                        """,
                        MediaType.APPLICATION_JSON));

        Optional<FoodQrProduct> result = client.findByBarcode("08801045121086");

        assertThat(result).isPresent();
        FoodQrProduct product = result.get();
        assertThat(product.name()).isEqualTo("오늘밥상 파채양념");
        assertThat(product.manufacturer()).isEqualTo("주식회사 오뚜기");
        assertThat(product.externalId()).isEqualTo("197202880024061");
        assertThat(product.rawIngredientText()).isEqualTo("설탕,   고추장").doesNotContain("<a", "<span");
        assertThat(product.allergens()).containsExactly("대두", "밀");
        assertThat(product.nutrients()).hasSize(2);
        assertThat(product.nutrients().get(0).name()).isEqualTo("열량");
        assertThat(product.nutrients().get(0).amount()).isEqualByComparingTo(BigDecimal.valueOf(235));
        assertThat(product.totalContent()).isEqualByComparingTo(BigDecimal.valueOf(90));
        assertThat(product.totalContentUnit()).isEqualTo("g");
        server.verify();
    }

    /**
     * 포털 API의 XML→JSON 변환이 숫자 필드를 문자열로 내려주는 경우를 재현한다 — 코어션
     * 예외로 요청 전체가 실패하면 안 되고, 그 필드만 판정 불가(null)로 건너뛰어야 한다.
     */
    @Test
    void 숫자_필드가_문자열로_와도_예외_없이_해당_필드만_건너뛴다() {
        server.expect(requestTo(containsString("/qr1001/F001")))
                .andRespond(withSuccess(
                        """
                        {"response":{"header":{"resultCode":"0000","resultMsg":"OK"},
                         "body":{"items":{"item":{"prdctNm":"테스트 제품","bzentyNm":"테스트 제조사",
                         "foodTypeCdNm":"기타"}}}}}
                        """,
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo(containsString("/qr1007/F007")))
                .andRespond(withSuccess(
                        """
                        {"response":{"header":{"resultCode":"0000","resultMsg":"OK"},"body":{"items":""}}}
                        """,
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo(containsString("/qr1008/F008")))
                .andRespond(withSuccess(
                        """
                        {"response":{"header":{"resultCode":"0000","resultMsg":"OK"},
                         "body":{"items":{"item":{"nirwmtNm":"열량","cta":"이상값","igrdUcd":"kcal"}}}}}
                        """,
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo(containsString("/qr1009/F009")))
                .andRespond(withSuccess(
                        """
                        {"response":{"header":{"resultCode":"0000","resultMsg":"OK"},"body":{"items":""}}}
                        """,
                        MediaType.APPLICATION_JSON));

        Optional<FoodQrProduct> result = client.findByBarcode("8801045121086");

        assertThat(result).isPresent();
        assertThat(result.get().nutrients()).hasSize(1);
        assertThat(result.get().nutrients().get(0).amount()).isNull();
        server.verify();
    }

    @Test
    void 응답_결과코드가_실패면_예외를_던진다() {
        server.expect(requestTo(containsString("/qr1001/F001")))
                .andRespond(withSuccess(
                        """
                        {"response":{"header":{"resultCode":"30","resultMsg":"등록되지 않은 서비스키"}}}
                        """,
                        MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.findByBarcode("8801045121086"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.EXTERNAL_API_ERROR);
    }

    @Test
    void 호출에_실패하면_원인_예외와_함께_던진다() {
        server.expect(requestTo(containsString("/qr1001/F001"))).andRespond(withServerError());

        assertThatThrownBy(() -> client.findByBarcode("8801045121086"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("푸드QR 조회에 실패했습니다.")
                .hasCauseInstanceOf(RestClientException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.EXTERNAL_API_ERROR);
    }

    @Test
    void 연결하지_못하면_503으로_던진다() {
        server.expect(requestTo(containsString("/qr1001/F001")))
                .andRespond(withException(new IOException("Connection refused")));

        assertThatThrownBy(() -> client.findByBarcode("8801045121086"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.EXTERNAL_API_UNAVAILABLE);
    }

    @Test
    void 카탈로그는_전체_건수를_다_받을_때까지_페이지를_넘긴다() {
        StringBuilder firstPage = new StringBuilder();
        for (int i = 0; i < 100; i++) {
            firstPage.append(i == 0 ? "" : ",")
                    .append("{\"brcdNo\":\"0880000000%04d\",\"prdctNm\":\"제품%d\",\"bzentyNm\":\"제조사\",".formatted(i, i))
                    .append("\"foodTypeCdNm\":\"과자\",\"lastMdfcnDt\":20251217}");
        }
        server.expect(requestTo(containsString("/qr1001/F001")))
                .andExpect(queryParam("pageNo", "1"))
                .andExpect(queryParam("numOfRows", "100"))
                .andRespond(withSuccess(
                        """
                        {"response":{"header":{"resultCode":"0000","resultMsg":"OK"},
                         "body":{"items":{"item":[%s]},"numOfRows":100,"pageNo":1,"totalCount":101}}}
                        """.formatted(firstPage),
                        MediaType.APPLICATION_JSON));
        // 마지막 페이지는 1건이라 배열이 아니라 객체로 온다.
        server.expect(requestTo(containsString("/qr1001/F001")))
                .andExpect(queryParam("pageNo", "2"))
                .andRespond(withSuccess(
                        """
                        {"response":{"header":{"resultCode":"0000","resultMsg":"OK"},
                         "body":{"items":{"item":{"brcdNo":"08801045121086","prdctNm":"오늘밥상 파채양념",
                          "bzentyNm":"주식회사 오뚜기","foodTypeCdNm":"소스","lastMdfcnDt":20261008}},
                          "numOfRows":100,"pageNo":2,"totalCount":101}}}
                        """,
                        MediaType.APPLICATION_JSON));

        List<FoodQrCatalogItem> catalog = client.listCatalog();

        assertThat(catalog).hasSize(101);
        assertThat(catalog.get(100))
                .isEqualTo(new FoodQrCatalogItem(
                        "08801045121086", "오늘밥상 파채양념", "주식회사 오뚜기", "소스", LocalDate.of(2026, 10, 8)));
        server.verify();
    }

    @Test
    void 카탈로그가_비어_있으면_한_번만_호출한다() {
        server.expect(requestTo(containsString("/qr1001/F001")))
                .andRespond(withSuccess(
                        """
                        {"response":{"header":{"resultCode":"0000","resultMsg":"OK"},
                         "body":{"items":"","numOfRows":100,"pageNo":1,"totalCount":0}}}
                        """,
                        MediaType.APPLICATION_JSON));

        assertThat(client.listCatalog()).isEmpty();
        server.verify();
    }
}
