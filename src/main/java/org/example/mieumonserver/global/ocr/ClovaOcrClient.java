package org.example.mieumonserver.global.ocr;

import java.io.IOException;
import java.net.URI;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.multipart.MultipartFile;

/**
 * NAVER CLOVA OCR(General) 연동. {@code ocr.vendor=clova}일 때만 빈으로 등록된다.
 *
 * <p>Invoke URL이 도메인별로 발급되는 완전한 엔드포인트라 {@code baseUrl}로 쪼개지 않고
 * 그대로 호출한다. 인증은 {@code X-OCR-SECRET} 헤더로 하며, 이미지는 multipart가 아니라
 * base64로 인코딩해 JSON 바디에 담는다.
 */
@Component
@ConditionalOnProperty(name = "ocr.vendor", havingValue = "clova")
public class ClovaOcrClient implements OcrClient {

    private static final String SECRET_HEADER = "X-OCR-SECRET";
    private static final String API_VERSION = "V2";
    private static final String LANG_KOREAN = "ko";
    private static final String IMAGE_NAME = "ingredient";
    private static final String DEFAULT_FORMAT = "jpg";
    private static final String INFER_RESULT_SUCCESS = "SUCCESS";

    private final RestClient restClient;
    private final URI invokeUri;
    private final String secretKey;

    public ClovaOcrClient(
            RestClient.Builder restClientBuilder,
            @Value("${ocr.clova.invoke-url}") String invokeUrl,
            @Value("${ocr.clova.secret-key}") String secretKey) {
        this.restClient = restClientBuilder.build();
        this.invokeUri = URI.create(invokeUrl);
        this.secretKey = secretKey;
    }

    @Override
    public String extractText(MultipartFile file) {
        OcrResponse response;
        try {
            response = restClient
                    .post()
                    .uri(invokeUri)
                    .header(SECRET_HEADER, secretKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(buildRequest(file))
                    .retrieve()
                    .body(OcrResponse.class);
        } catch (RestClientException e) {
            throw new BusinessException(ErrorCode.INTERNAL_SERVER_ERROR, "OCR 텍스트 추출에 실패했습니다.");
        }
        return extractText(response);
    }

    private OcrRequest buildRequest(MultipartFile file) {
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.INTERNAL_SERVER_ERROR, "이미지를 읽을 수 없습니다.");
        }
        return new OcrRequest(
                API_VERSION,
                UUID.randomUUID().toString(),
                System.currentTimeMillis(),
                LANG_KOREAN,
                List.of(new OcrImage(format(file), IMAGE_NAME, Base64.getEncoder().encodeToString(bytes))));
    }

    private String format(MultipartFile file) {
        String extension = StringUtils.getFilenameExtension(file.getOriginalFilename());
        return extension == null || extension.isBlank() ? DEFAULT_FORMAT : extension.toLowerCase(Locale.ROOT);
    }

    /**
     * CLOVA는 인식 결과를 단어 단위 field로 쪼개서 주고, 원문의 줄바꿈 위치를 {@code lineBreak}로
     * 알려준다. 원재료 표기는 줄바꿈이 항목 구분 역할을 하는 경우가 많아 그대로 살려서 조립한다.
     */
    private String extractText(OcrResponse response) {
        if (response == null || response.images() == null || response.images().isEmpty()) {
            throw new BusinessException(ErrorCode.INTERNAL_SERVER_ERROR, "OCR 응답이 비어 있습니다.");
        }
        OcrImageResult image = response.images().get(0);
        if (!INFER_RESULT_SUCCESS.equals(image.inferResult())) {
            throw new BusinessException(ErrorCode.INTERNAL_SERVER_ERROR, "OCR 텍스트 추출에 실패했습니다.");
        }
        if (image.fields() == null || image.fields().isEmpty()) {
            return "";
        }

        StringBuilder text = new StringBuilder();
        for (OcrField field : image.fields()) {
            text.append(field.inferText());
            text.append(Boolean.TRUE.equals(field.lineBreak()) ? '\n' : ' ');
        }
        return text.toString().strip();
    }

    private record OcrRequest(String version, String requestId, long timestamp, String lang, List<OcrImage> images) {}

    private record OcrImage(String format, String name, String data) {}

    private record OcrResponse(List<OcrImageResult> images) {}

    private record OcrImageResult(String inferResult, String message, List<OcrField> fields) {}

    private record OcrField(String inferText, Boolean lineBreak) {}
}
