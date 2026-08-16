package org.example.mieumonserver.global.storage;

import static org.assertj.core.api.Assertions.assertThat;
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
}
