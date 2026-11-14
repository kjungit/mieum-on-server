package org.example.mieumonserver.global.ocr;

import org.springframework.web.multipart.MultipartFile;

/**
 * OCR 텍스트 추출 추상화. {@code ocr.vendor} 프로퍼티로 구현체를 고른다 —
 * {@code clova}면 {@link ClovaOcrClient}, {@code none}(기본값)이면
 * {@link NotConfiguredOcrClient}가 등록된다.
 */
public interface OcrClient {

    /**
     * 이미지에서 텍스트를 추출한다.
     */
    String extractText(MultipartFile file);
}
