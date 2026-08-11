package org.example.mieumonserver.global.ocr;

import org.springframework.web.multipart.MultipartFile;

/**
 * OCR 텍스트 추출 추상화. 벤더(CLOVA OCR/Google Vision 등)가 정해지면 이 인터페이스의
 * 구현체만 추가하면 된다. 아직 벤더 미정이라 {@link NotConfiguredOcrClient}만 있다.
 */
public interface OcrClient {

    /**
     * 이미지에서 텍스트를 추출한다.
     */
    String extractText(MultipartFile file);
}
