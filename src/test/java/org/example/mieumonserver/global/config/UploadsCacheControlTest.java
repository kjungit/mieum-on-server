package org.example.mieumonserver.global.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@SpringBootTest
@AutoConfigureMockMvc
class UploadsCacheControlTest {

    @Autowired
    private MockMvcTester mvc;

    @Value("${app.storage.local-dir}")
    private String localDir;

    @Test
    void 업로드_이미지는_1년_immutable로_캐시된다() throws IOException {
        Path dir = Files.createDirectories(Path.of(localDir));
        Path file = Files.writeString(dir.resolve("cache-control-test.txt"), "x");
        try {
            assertThat(mvc.get().uri("/uploads/cache-control-test.txt"))
                    .hasStatus(HttpStatus.OK)
                    .headers()
                    .hasValue(HttpHeaders.CACHE_CONTROL, "max-age=31536000, public, immutable")
                    // 확장자로 Content-Type이 정해지는 정적 파일이라 브라우저 스니핑을 막는다(Spring Security 기본 헤더).
                    .hasValue("X-Content-Type-Options", "nosniff");
        } finally {
            Files.deleteIfExists(file);
        }
    }
}
