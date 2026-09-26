package org.example.mieumonserver.domain.chat.controller;

import static org.springframework.test.web.servlet.assertj.MockMvcTester.create;

import org.example.mieumonserver.domain.user.entity.User;
import org.example.mieumonserver.domain.user.entity.UserRole;
import org.example.mieumonserver.domain.user.repository.UserRepository;
import org.example.mieumonserver.global.security.jwt.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ChatControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private MockMvcTester mvcTester;
    private String accessToken;

    @BeforeEach
    void setUp() {
        mvcTester = create(mockMvc);
        User user =
                userRepository.save(User.builder().email("chat-tester@mieumon.com").password("x").nickname("테스터").build());
        accessToken = jwtTokenProvider.generateAccessToken(user.getId(), UserRole.USER.name());
    }

    @Test
    void 토큰_없이_질문하면_401이다() {
        mvcTester
                .post()
                .uri("/api/chat")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"message":"MSG가 뭐야?"}
                        """)
                .exchange()
                .assertThat()
                .hasStatus(401);
    }

    @Test
    void 개인화_키워드가_있어도_아이_제품_정보가_없으면_LLM_호출_없이_안내문구를_반환한다() {
        mvcTester
                .post()
                .uri("/api/chat")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"message":"우리 아이 먹여도 돼?"}
                        """)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.intent")
                .isEqualTo("NEEDS_CONTEXT");
    }

    @Test
    void 지식_질문은_AI_벤더가_연동되지_않아_500이다() {
        // ai.vendor가 설정되지 않은 테스트 환경에서는 NotConfiguredEmbeddingClient가 대신 등록되어
        // 실제 임베딩/LLM 호출 없이 여기서 막힌다 — 벤더 연동 전까지는 의도된 동작이다.
        mvcTester
                .post()
                .uri("/api/chat")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"message":"MSG가 뭐야?"}
                        """)
                .exchange()
                .assertThat()
                .hasStatus(500);
    }

    @Test
    void 빈_메시지는_400이다() {
        mvcTester
                .post()
                .uri("/api/chat")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"message":""}
                        """)
                .exchange()
                .assertThat()
                .hasStatus(400);
    }
}
