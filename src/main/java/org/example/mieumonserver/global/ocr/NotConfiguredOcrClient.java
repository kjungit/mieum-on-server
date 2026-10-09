package org.example.mieumonserver.global.ocr;

import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

/**
 * OCR 연동이 설정되지 않은 상태의 기본 구현체. 앱은 정상 기동하지만 실제로 호출하면
 * 설정이 안 되어 있다는 걸 명확히 알려준다. {@code ocr.vendor=clova}로 두면
 * {@link ClovaOcrClient}가 대신 등록된다.
 */
@Component
@ConditionalOnProperty(name = "ocr.vendor", havingValue = "none", matchIfMissing = true)
public class NotConfiguredOcrClient implements OcrClient {

    @Override
    public String extractText(MultipartFile file) {
        throw new BusinessException(ErrorCode.EXTERNAL_API_UNAVAILABLE, "OCR 연동이 아직 설정되지 않았습니다.");
    }
}
