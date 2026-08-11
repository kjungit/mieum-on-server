package org.example.mieumonserver.domain.user.controller;

import static org.springframework.test.web.servlet.assertj.MockMvcTester.create;

import org.example.mieumonserver.domain.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    private MockMvcTester mvcTester;

    @BeforeEach
    void setUp() {
        mvcTester = create(mockMvc);
    }

    @Test
    void 회원가입에_성공하면_201과_회원_정보를_반환한다() {
        mvcTester
                .post()
                .uri("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                        """
                        {"email":"signup@mieumon.com","password":"password1234","nickname":"닉네임"}
                        """)
                .exchange()
                .assertThat()
                .hasStatus(201)
                .bodyJson()
                .extractingPath("$.data.email")
                .isEqualTo("signup@mieumon.com");
    }

    @Test
    void 이메일_형식이_아니면_회원가입에_실패한다() {
        mvcTester
                .post()
                .uri("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                        """
                        {"email":"invalid-email","password":"password1234","nickname":"닉네임"}
                        """)
                .exchange()
                .assertThat()
                .hasStatus(400);
    }

    @Test
    void 이미_가입된_이메일이면_회원가입에_실패한다() {
        signUp("dup@mieumon.com");

        mvcTester
                .post()
                .uri("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                        """
                        {"email":"dup@mieumon.com","password":"password1234","nickname":"닉네임2"}
                        """)
                .exchange()
                .assertThat()
                .hasStatus(409);
    }

    @Test
    void 가입한_이메일과_비밀번호로_로그인하면_토큰을_발급한다() {
        signUp("login@mieumon.com");

        mvcTester
                .post()
                .uri("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                        """
                        {"email":"login@mieumon.com","password":"password1234"}
                        """)
                .exchange()
                .assertThat()
                .hasStatus(200)
                .bodyJson()
                .extractingPath("$.data.tokenType")
                .isEqualTo("Bearer");
    }

    @Test
    void 비밀번호가_틀리면_로그인에_실패한다() {
        signUp("wrongpw@mieumon.com");

        mvcTester
                .post()
                .uri("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                        """
                        {"email":"wrongpw@mieumon.com","password":"wrong-password"}
                        """)
                .exchange()
                .assertThat()
                .hasStatus(401);
    }

    private void signUp(String email) {
        mvcTester
                .post()
                .uri("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                        """
                        {"email":"%s","password":"password1234","nickname":"닉네임"}
                        """
                                .formatted(email))
                .exchange()
                .assertThat()
                .hasStatus(201);
    }
}
