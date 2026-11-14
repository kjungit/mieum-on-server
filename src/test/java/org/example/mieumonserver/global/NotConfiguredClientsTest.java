package org.example.mieumonserver.global;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.stream.Stream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.example.mieumonserver.global.ai.AiExplanationPrompt;
import org.example.mieumonserver.global.ai.ChatPrompt;
import org.example.mieumonserver.global.ai.NotConfiguredAiExplanationClient;
import org.example.mieumonserver.global.ai.NotConfiguredChatCompletionClient;
import org.example.mieumonserver.global.ai.NotConfiguredEmbeddingClient;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.example.mieumonserver.global.foodqr.NotConfiguredFoodQrClient;
import org.example.mieumonserver.global.oauth.NotConfiguredOAuth2Client;
import org.example.mieumonserver.global.ocr.NotConfiguredOcrClient;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.mock.web.MockMultipartFile;

/**
 * 벤더 설정이 없을 때 등록되는 NotConfigured* 클라이언트는 모두 503(E002)을 던져야 한다 —
 * 앱·웹은 이 코드를 보고 "잠시 후 다시 시도" 안내를 띄운다.
 */
class NotConfiguredClientsTest {

    static Stream<Arguments> calls() {
        NotConfiguredOAuth2Client oauth = new NotConfiguredOAuth2Client("카카오");
        return Stream.of(
                Arguments.of("AI 설명", (ThrowingCallable) () -> new NotConfiguredAiExplanationClient()
                        .explain(new AiExplanationPrompt("아이 서준(14개월)", 
                                "제품", "GREEN", false, List.of(), List.of(), List.of(), List.of(), List.of()))),
                Arguments.of("챗봇", (ThrowingCallable) () -> new NotConfiguredChatCompletionClient()
                        .answer(new ChatPrompt(null, "질문", false, null, false, List.of(), List.of(), List.of(), List.of()))),
                Arguments.of("임베딩", (ThrowingCallable) () -> new NotConfiguredEmbeddingClient().embed("텍스트")),
                Arguments.of("OCR", (ThrowingCallable) () -> new NotConfiguredOcrClient()
                        .extractText(new MockMultipartFile("file", "raw.jpg", "image/jpeg", "content".getBytes()))),
                Arguments.of("푸드QR 바코드 조회",
                        (ThrowingCallable) () -> new NotConfiguredFoodQrClient().findByBarcode("8801234567890")),
                Arguments.of("OAuth 인가 URL",
                        (ThrowingCallable) () -> oauth.buildAuthorizationUrl("state", "http://localhost/callback")),
                Arguments.of("OAuth 사용자 정보",
                        (ThrowingCallable) () -> oauth.fetchUserInfo("code", "http://localhost/callback")));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("calls")
    void 호출하면_503_예외를_던진다(String name, ThrowingCallable call) {
        assertThatThrownBy(call)
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.EXTERNAL_API_UNAVAILABLE);
    }
}
