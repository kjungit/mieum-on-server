package org.example.mieumonserver.global.exception;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.example.mieumonserver.global.alert.AlertNotifier;
import org.example.mieumonserver.global.alert.AlertProperties;
import org.example.mieumonserver.global.alert.ExternalFailureMonitor;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpMethod;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

class GlobalExceptionHandlerTest {

    private final RecordingNotifier notifier = new RecordingNotifier();
    private final GlobalExceptionHandler handler = new GlobalExceptionHandler(
            new ExternalFailureMonitor(notifier, new AlertProperties("", "test", "", 2, 5, 10)));

    static class RecordingNotifier implements AlertNotifier {
        final List<String> titles = new ArrayList<>();

        @Override
        public void send(String title, String detail) {
            titles.add(title);
        }
    }

    @Test
    void 외부_연동_실패가_임계치만큼_반복되면_알림을_보낸다() {
        BusinessException failure = new BusinessException(ErrorCode.EXTERNAL_API_UNAVAILABLE, "푸드QR 조회에 실패했습니다.");

        handler.handleBusinessException(failure);
        assertThat(notifier.titles).isEmpty();
        handler.handleBusinessException(failure);

        assertThat(notifier.titles).containsExactly("외부 연동 실패 급증");
    }

    @Test
    void 업로드_용량_초과는_500이_아니라_413이다() {
        ResponseEntity<ErrorResponse> response =
                handler.handleMaxUploadSizeExceededException(new MaxUploadSizeExceededException(10 * 1024 * 1024));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getCode()).isEqualTo("C006");
    }

    @Test
    void 없는_경로는_404_잘못된_메서드는_405_파라미터_누락은_400이다() {
        assertThat(handler.handleNotFound(new NoResourceFoundException(HttpMethod.GET, "/uploads/x.jpg", "/uploads/x.jpg")).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(handler.handleMethodNotSupported(new HttpRequestMethodNotSupportedException("PATCH")).getStatusCode())
                .isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(handler.handleBadRequest(new MissingServletRequestParameterException("productId", "Long")).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void 유니크_제약_위반은_409다() {
        ResponseEntity<ErrorResponse> response =
                handler.handleDataIntegrityViolation(new DataIntegrityViolationException("duplicate key"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getCode()).isEqualTo("C004");
    }
}
