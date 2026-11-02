package org.example.mieumonserver.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.assertj.MockMvcTester.create;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;

/** 로드밸런서·배포 플랫폼의 헬스체크는 토큰 없이 호출되므로 인증 없이 200이어야 한다. */
@SpringBootTest
@AutoConfigureMockMvc
class HealthEndpointTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void 헬스체크는_인증_없이_호출할_수_있다() {
        assertThat(create(mockMvc).get().uri("/actuator/health").exchange())
                .hasStatus(HttpStatus.OK)
                .bodyJson()
                .extractingPath("$.status")
                .isEqualTo("UP");
    }

    @Test
    void 헬스체크_외_actuator_엔드포인트는_노출하지_않는다() {
        assertThat(create(mockMvc).get().uri("/actuator/env").exchange()).hasStatus(HttpStatus.UNAUTHORIZED);
    }
}
