package org.example.mieumonserver.global.exception;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;

class BusinessExceptionTest {

    @Test
    void 연결_실패나_타임아웃은_503이다() {
        ResourceAccessException cause = new ResourceAccessException("timeout", new IOException("Read timed out"));

        BusinessException e = BusinessException.externalApiFailure("조회에 실패했습니다.", cause);

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.EXTERNAL_API_UNAVAILABLE);
        assertThat(e.getErrorCode().getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(e).hasMessage("조회에 실패했습니다.").hasCause(cause);
    }

    @Test
    void 외부가_오류로_응답하면_502다() {
        BusinessException e = BusinessException.externalApiFailure(
                "조회에 실패했습니다.", new HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR));

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.EXTERNAL_API_ERROR);
        assertThat(e.getErrorCode().getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY);
    }

    @Test
    void 응답을_해석하지_못하면_502다() {
        BusinessException e =
                BusinessException.externalApiFailure("조회에 실패했습니다.", new RestClientException("변환 실패"));

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.EXTERNAL_API_ERROR);
    }

    @Test
    void 연동_미설정은_503이다() {
        BusinessException e = BusinessException.notConfigured("OCR");

        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.EXTERNAL_API_UNAVAILABLE);
        assertThat(e).hasMessage("OCR 연동이 아직 설정되지 않았습니다.");
    }
}
