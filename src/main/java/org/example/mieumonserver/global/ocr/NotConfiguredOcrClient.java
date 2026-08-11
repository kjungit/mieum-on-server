package org.example.mieumonserver.global.ocr;

import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

/**
 * OCR 벤더가 아직 정해지지 않은 상태의 기본 구현체. 앱은 정상 기동하지만 실제로 호출하면
 * 설정이 안 되어 있다는 걸 명확히 알려준다 — 기획서 v1 5장 (CLOVA OCR / Google Vision 후보,
 * 계정/자격증명 미확보).
 */
@Component
public class NotConfiguredOcrClient implements OcrClient {

    @Override
    public String extractText(MultipartFile file) {
        throw new BusinessException(ErrorCode.INTERNAL_SERVER_ERROR, "OCR 연동이 아직 설정되지 않았습니다.");
    }
}
