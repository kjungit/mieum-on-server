package org.example.mieumonserver.global.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

/**
 * 로컬 파일시스템에 실제로 저장하는 개발용 구현체. 외부 계정 없이 오늘 바로 동작한다.
 * S3 등으로 교체할 때는 {@link ImageStorage} 구현체만 바꾸면 된다.
 */
@Component
public class LocalFileImageStorage implements ImageStorage {

    private static final Logger log = LoggerFactory.getLogger(LocalFileImageStorage.class);
    private static final String URL_PREFIX = "/uploads/";

    private final Path localDir;

    public LocalFileImageStorage(@Value("${app.storage.local-dir}") String localDir) {
        this.localDir = Path.of(localDir);
    }

    @Override
    public String upload(MultipartFile file) {
        try {
            Files.createDirectories(localDir);
            // 확장자는 요청 파일명이 아니라 실제 바이트로 정한다(ImageFormat) — 파일명을 믿으면 .html로 저장돼 서빙될 수 있다.
            ImageFormat format = ImageFormat.detect(readHeader(file));
            if (format == null) {
                throw new BusinessException(ErrorCode.INVALID_INPUT_VALUE, "지원하지 않는 이미지 형식입니다. (JPEG, PNG, WebP, HEIC)");
            }
            String filename = UUID.randomUUID() + "." + format.extension();
            Path target = localDir.resolve(filename);
            file.transferTo(target);
            return URL_PREFIX + filename;
        } catch (IOException | IllegalStateException e) {
            throw new BusinessException(ErrorCode.INTERNAL_SERVER_ERROR, "이미지 저장에 실패했습니다.");
        }
    }

    private static byte[] readHeader(MultipartFile file) throws IOException {
        try (var in = file.getInputStream()) {
            return in.readNBytes(ImageFormat.HEADER_LENGTH);
        }
    }

    @Override
    public void delete(String imageUrl) {
        Path target = resolveWithin(imageUrl);
        if (target == null) {
            return;
        }
        try {
            Files.deleteIfExists(target);
        } catch (IOException e) {
            // 파기 배치는 남은 사용자를 계속 처리해야 한다 — 한 파일 때문에 중단시키지 않는다.
            log.warn("업로드 이미지 삭제에 실패했습니다. path={}", target);
        }
    }

    /**
     * URL이 아니라 파일명만 믿는다. DB에 들어 있는 값이라도 {@code ../}가 섞이면 업로드
     * 디렉터리 밖 파일을 지울 수 있으므로, 정규화한 경로가 업로드 디렉터리 안인지 확인한다.
     */
    private Path resolveWithin(String imageUrl) {
        if (imageUrl == null || !imageUrl.startsWith(URL_PREFIX)) {
            return null;
        }
        Path base = localDir.toAbsolutePath().normalize();
        Path target = base.resolve(imageUrl.substring(URL_PREFIX.length()))
                .toAbsolutePath()
                .normalize();
        return target.startsWith(base) ? target : null;
    }
}
