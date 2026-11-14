package org.example.mieumonserver.global.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class SlackAlertNotifierTest {

    private static final String WEBHOOK = "https://hooks.slack.com/services/T000/B000/XXXX";

    @Test
    void 웹훅에_환경과_제목을_붙인_텍스트를_보낸다() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(WEBHOOK))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.text", Matchers.containsString("[미음:ON production] 푸드QR 카탈로그 동기화 실패")))
                .andRespond(withSuccess("ok", MediaType.TEXT_PLAIN));
        SlackAlertNotifier notifier = new SlackAlertNotifier(builder, WEBHOOK, "production");

        notifier.send("푸드QR 카탈로그 동기화 실패", "목록을 받지 못했습니다");

        server.verify();
    }

    @Test
    void 전송에_실패해도_예외를_올리지_않는다() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(WEBHOOK)).andRespond(withServerError());
        SlackAlertNotifier notifier = new SlackAlertNotifier(builder, WEBHOOK, "production");

        assertThatCode(() -> notifier.send("제목", "내용")).doesNotThrowAnyException();
        assertThat(notifier.format("제목", "내용")).startsWith(":rotating_light: *[미음:ON production] 제목*");
    }
}
