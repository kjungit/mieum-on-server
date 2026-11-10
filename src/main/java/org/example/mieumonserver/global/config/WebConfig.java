package org.example.mieumonserver.global.config;

import java.nio.file.Path;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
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
        // 파일명이 UUID라 같은 URL의 내용은 바뀌지 않는다 — 앱이 한 번 받은 이미지를 다시 받지 않게
        // 1년 immutable로 둔다. 삭제된 파일(탈퇴 파기)은 URL도 함께 사라지므로 오래 캐시돼도 문제없다.
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations(resourceLocation())
                .setCacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable());
    }

    /**
     * 상대 경로로 들어와도 file: 리소스 위치가 항상 유효하도록 절대 경로로 정규화한다.
     *
     * <p>{@code Path.toUri()}는 디렉토리가 "지금 디스크에 존재할 때만" 후미 슬래시를 붙인다 —
     * 배포 직후처럼 업로드 디렉토리가 아직 없는 시점에 기동하면 슬래시 없는 file: URI가 되고,
     * Spring은 후미 슬래시 없는 위치를 파일로 취급해 부모 디렉토리 기준으로 리소스를 찾는다.
     * {@code LocalFileImageStorage.upload()}가 나중에 디렉토리를 만들어도 이미 잘못 고정된
     * 기준 경로는 그대로라 {@code /uploads/**} 요청이 계속 404가 난다. 디렉토리 존재 여부와
     * 무관하게 항상 디렉토리 기준으로 해석되도록 슬래시를 직접 보장한다.
     */
    String resourceLocation() {
        String location = Path.of(localDir).toAbsolutePath().normalize().toUri().toString();
        return location.endsWith("/") ? location : location + "/";
    }
}
