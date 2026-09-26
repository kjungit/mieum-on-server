package org.example.mieumonserver.global.ocr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.example.mieumonserver.global.exception.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.multipart.MultipartFile;

class ClovaOcrClientTest {

    private static final String INVOKE_URL = "https://test.apigw.ntruss.com/custom/v1/1/abc/general";
    private static final byte[] IMAGE_BYTES = "fake-image-bytes".getBytes(StandardCharsets.UTF_8);

    private MockRestServiceServer server;
    private ClovaOcrClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new ClovaOcrClient(builder, INVOKE_URL, "test-secret");
    }

    @Test
    void invoke_url이_비어있으면_기동_시점에_실패한다() {
        RestClient.Builder builder = RestClient.builder();

        assertThatThrownBy(() -> new ClovaOcrClient(builder, "", "test-secret"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("CLOVA_OCR_INVOKE_URL");
    }

    @Test
    void invoke_url이_null이면_기동_시점에_실패한다() {
        RestClient.Builder builder = RestClient.builder();

        assertThatThrownBy(() -> new ClovaOcrClient(builder, null, "test-secret"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("CLOVA_OCR_INVOKE_URL");
    }

    private MultipartFile image(String filename) {
        return new MockMultipartFile("image", filename, MediaType.IMAGE_JPEG_VALUE, IMAGE_BYTES);
    }

    @Test
    void 시크릿_헤더와_base64_이미지를_담아_요청한다() {
        server.expect(requestTo(INVOKE_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-OCR-SECRET", "test-secret"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.version").value("V2"))
                .andExpect(jsonPath("$.lang").value("ko"))
                .andExpect(jsonPath("$.images[0].format").value("jpg"))
                .andExpect(jsonPath("$.images[0].data").value(Base64.getEncoder().encodeToString(IMAGE_BYTES)))
                .andRespond(withSuccess(
                        """
                        {"images":[{"inferResult":"SUCCESS","message":"SUCCESS","fields":[
                         {"inferText":"설탕,","lineBreak":false},
                         {"inferText":"고추장","lineBreak":true}
                        ]}]}
                        """,
                        MediaType.APPLICATION_JSON));

        String text = client.extractText(image("label.JPG"));

        assertThat(text).isEqualTo("설탕, 고추장");
        server.verify();
    }

    @Test
    void lineBreak가_true인_field_뒤에는_줄바꿈을_넣는다() {
        server.expect(requestTo(INVOKE_URL))
                .andRespond(withSuccess(
                        """
                        {"images":[{"inferResult":"SUCCESS","fields":[
                         {"inferText":"원재료명","lineBreak":true},
                         {"inferText":"설탕,","lineBreak":false},
                         {"inferText":"소금","lineBreak":false}
                        ]}]}
                        """,
                        MediaType.APPLICATION_JSON));

        String text = client.extractText(image("label.jpg"));

        assertThat(text).isEqualTo("원재료명\n설탕, 소금");
    }

    @Test
    void 확장자가_없으면_기본_포맷으로_요청한다() {
        server.expect(requestTo(INVOKE_URL))
                .andExpect(jsonPath("$.images[0].format").value("jpg"))
                .andRespond(withSuccess(
                        """
                        {"images":[{"inferResult":"SUCCESS","fields":[{"inferText":"설탕","lineBreak":false}]}]}
                        """,
                        MediaType.APPLICATION_JSON));

        client.extractText(image("label"));

        server.verify();
    }

    @Test
    void 인식에_실패한_응답이면_예외를_던진다() {
        server.expect(requestTo(INVOKE_URL))
                .andRespond(withSuccess(
                        """
                        {"images":[{"inferResult":"FAILURE","message":"unsupported format","fields":[]}]}
                        """,
                        MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.extractText(image("label.jpg")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("OCR 텍스트 추출에 실패했습니다.");
    }

    @Test
    void 인식_결과가_비어있으면_빈_문자열을_반환한다() {
        server.expect(requestTo(INVOKE_URL))
                .andRespond(withSuccess(
                        """
                        {"images":[{"inferResult":"SUCCESS","fields":[]}]}
                        """,
                        MediaType.APPLICATION_JSON));

        assertThat(client.extractText(image("label.jpg"))).isEmpty();
    }

    @Test
    void images가_없는_응답이면_예외를_던진다() {
        server.expect(requestTo(INVOKE_URL))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.extractText(image("label.jpg")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("OCR 응답이 비어 있습니다.");
    }

    @Test
    void 호출에_실패하면_예외를_던진다() {
        server.expect(requestTo(INVOKE_URL)).andRespond(withServerError());

        assertThatThrownBy(() -> client.extractText(image("label.jpg")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("OCR 텍스트 추출에 실패했습니다.")
                .hasCauseInstanceOf(RestClientException.class);
    }
}
