package org.example.mieumonserver.global.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** 기본 테스트 설정은 제한을 끈다 — 여기서만 켜고 한도를 2로 낮춰 세 번째 요청이 429인지 본다. */
@SpringBootTest(properties = {"app.rate-limit.enabled=true", "app.rate-limit.auth-per-minute=2"})
@AutoConfigureMockMvc
class RateLimitFilterTest {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void 같은_IP의_로그인_시도가_한도를_넘으면_429를_에러_응답_형식으로_돌려준다() {
        String body = "{\"email\":\"nobody@mieumon.test\",\"password\":\"wrong-password\"}";

        for (int i = 0; i < 2; i++) {
            assertThat(mvc.post().uri("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                    .hasStatus(HttpStatus.UNAUTHORIZED);
        }

        assertThat(mvc.post().uri("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .hasStatus(HttpStatus.TOO_MANY_REQUESTS)
                .bodyJson()
                .extractingPath("$.code")
                .isEqualTo("C007");
    }

    @Test
    void 제한_대상이_아닌_경로는_세지_않는다() {
        for (int i = 0; i < 5; i++) {
            assertThat(mvc.get().uri("/actuator/health")).hasStatus(HttpStatus.OK);
        }
    }
}
