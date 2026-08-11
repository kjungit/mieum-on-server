package org.example.mieumonserver.global.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

/**
 * 로컬 파일시스템에 실제로 저장하는 개발용 구현체. 외부 계정 없이 오늘 바로 동작한다.
 * S3 등으로 교체할 때는 {@link ImageStorage} 구현체만 바꾸면 된다.
 */
@Component
public class LocalFileImageStorage implements ImageStorage {

    private final Path localDir;

    public LocalFileImageStorage(@Value("${app.storage.local-dir}") String localDir) {
        this.localDir = Path.of(localDir);
    }

    @Override
    public String upload(MultipartFile file) {
        try {
            Files.createDirectories(localDir);
            String extension = StringUtils.getFilenameExtension(file.getOriginalFilename());
            String filename = UUID.randomUUID() + (extension != null ? "." + extension : "");
            Path target = localDir.resolve(filename);
            file.transferTo(target);
            return "/uploads/" + filename;
        } catch (IOException | IllegalStateException e) {
            throw new BusinessException(ErrorCode.INTERNAL_SERVER_ERROR, "이미지 저장에 실패했습니다.");
        }
    }
}
