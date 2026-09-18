package org.example.mieumonserver.global.config;

import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * {@code global.storage.LocalFileImageStorage}가 반환하는 {@code /uploads/{filename}} URL을
 * 실제로 서빙한다 — 핸들러가 없으면 OCR 스캔 응답의 imageUrl이 그대로 404가 된다.
 *
 * <p>로컬 개발용 구현({@code LocalFileImageStorage})과 짝을 이루므로, 운영에서 스토리지를
 * S3 등으로 교체하면 이 핸들러도 함께 제거한다.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final String localDir;

    public WebConfig(@Value("${app.storage.local-dir}") String localDir) {
        this.localDir = localDir;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // 상대 경로로 들어와도 file: 리소스 위치가 항상 유효하도록 절대 경로로 정규화한다.
        String location = Path.of(localDir).toAbsolutePath().normalize().toUri().toString();
        registry.addResourceHandler("/uploads/**").addResourceLocations(location);
    }
}
