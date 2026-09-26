package org.example.mieumonserver.global.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.example.mieumonserver.global.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

class LocalFileImageStorageTest {

    @TempDir
    Path tempDir;

    @Test
    void 업로드하면_uploads_경로로_시작하는_URL을_반환한다() {
        LocalFileImageStorage imageStorage = new LocalFileImageStorage(tempDir.toString());
        MockMultipartFile file = new MockMultipartFile("file", "raw.jpg", "image/jpeg", "content".getBytes());

        String url = imageStorage.upload(file);

        assertThat(url).startsWith("/uploads/").endsWith(".jpg");
    }

    @Test
    void 업로드한_파일이_실제로_디스크에_생성된다() {
        LocalFileImageStorage imageStorage = new LocalFileImageStorage(tempDir.toString());
        MockMultipartFile file = new MockMultipartFile("file", "raw.png", "image/png", "content".getBytes());

        String url = imageStorage.upload(file);

        String filename = url.substring("/uploads/".length());
        assertThat(Files.exists(tempDir.resolve(filename))).isTrue();
    }

    @Test
    void 확장자가_없는_파일도_업로드된다() {
        LocalFileImageStorage imageStorage = new LocalFileImageStorage(tempDir.toString());
        MockMultipartFile file = new MockMultipartFile("file", "noextension", "application/octet-stream", "content".getBytes());

        String url = imageStorage.upload(file);

        assertThat(url).startsWith("/uploads/");
        assertThat(url).doesNotContain(".");
    }

    @Test
    void 파일_저장에_실패하면_예외를_던진다() throws IOException {
        LocalFileImageStorage imageStorage = new LocalFileImageStorage(tempDir.toString());
        MultipartFile file = mock(MultipartFile.class);
        when(file.getOriginalFilename()).thenReturn("raw.jpg");
        doThrow(new IOException("disk full")).when(file).transferTo(any(Path.class));

        assertThatThrownBy(() -> imageStorage.upload(file)).isInstanceOf(BusinessException.class);
    }

    @Test
    void 업로드한_파일을_지운다() throws IOException {
        Path file = Files.writeString(tempDir.resolve("scan.jpg"), "image");
        LocalFileImageStorage imageStorage = new LocalFileImageStorage(tempDir.toString());

        imageStorage.delete("/uploads/scan.jpg");

        assertThat(file).doesNotExist();
    }

    @Test
    void 이미_없는_파일을_지워도_예외를_던지지_않는다() {
        // 파기 배치가 한 건 때문에 통째로 멈추면 나머지 사용자의 파기가 밀린다.
        LocalFileImageStorage imageStorage = new LocalFileImageStorage(tempDir.toString());

        assertThatCode(() -> imageStorage.delete("/uploads/없는파일.jpg")).doesNotThrowAnyException();
    }

    @Test
    void 업로드_디렉터리_밖을_가리키는_경로는_지우지_않는다() throws IOException {
        Path outside = Files.writeString(tempDir.resolveSibling("secret.txt"), "건드리면 안 되는 파일");
        LocalFileImageStorage imageStorage = new LocalFileImageStorage(tempDir.toString());

        imageStorage.delete("/uploads/../secret.txt");

        assertThat(outside).exists();
    }

    @Test
    void 업로드_경로_형식이_아닌_URL은_무시한다() throws IOException {
        Path file = Files.writeString(tempDir.resolve("scan.jpg"), "image");
        LocalFileImageStorage imageStorage = new LocalFileImageStorage(tempDir.toString());

        imageStorage.delete("https://cdn.example.com/scan.jpg");
        imageStorage.delete(null);

        assertThat(file).exists();
    }
}
