package org.example.mieumonserver.global.ocr;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

class NotConfiguredOcrClientTest {

    @Test
    void 호출하면_설정되지_않았다는_예외를_던진다() {
        NotConfiguredOcrClient client = new NotConfiguredOcrClient();
        MockMultipartFile file = new MockMultipartFile("file", "raw.jpg", "image/jpeg", "content".getBytes());

        assertThatThrownBy(() -> client.extractText(file))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.EXTERNAL_API_UNAVAILABLE);
    }
}
