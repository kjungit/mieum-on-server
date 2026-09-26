package org.example.mieumonserver.global.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class WebConfigTest {

    /**
     * 업로드 디렉토리가 아직 없는 상태(배포 직후)를 재현한다 — Path.toUri()는 이때 후미
     * 슬래시를 붙이지 않아, 고치기 전에는 리소스 위치가 파일 취급되어 /uploads/** 요청이
     * 404가 나던 지점이다.
     */
    @Test
    void 업로드_디렉토리가_없어도_리소스_위치는_슬래시로_끝난다() throws IOException {
        Path parent = Files.createTempDirectory("web-config-test");
        Path notYetCreated = parent.resolve("uploads");
        WebConfig webConfig = new WebConfig(notYetCreated.toString());

        String location = webConfig.resourceLocation();

        assertThat(location).endsWith("/");
        assertThat(Files.exists(notYetCreated)).isFalse();
    }

    @Test
    void 업로드_디렉토리가_이미_있어도_리소스_위치는_슬래시로_끝난다() throws IOException {
        Path existing = Files.createTempDirectory("web-config-test-existing");
        WebConfig webConfig = new WebConfig(existing.toString());

        String location = webConfig.resourceLocation();

        assertThat(location).endsWith("/");
    }
}
