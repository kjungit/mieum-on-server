package org.example.mieumonserver.global.storage;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class ImageFormatTest {

    @Test
    void 시그니처로_형식을_가린다() {
        assertThat(ImageFormat.detect(new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F', 0, 1}))
                .isEqualTo(ImageFormat.JPEG);
        assertThat(ImageFormat.detect(new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D}))
                .isEqualTo(ImageFormat.PNG);
        assertThat(ImageFormat.detect("RIFF\u0000\u0000\u0000\u0000WEBPVP8 ".getBytes(StandardCharsets.ISO_8859_1)))
                .isEqualTo(ImageFormat.WEBP);
        assertThat(ImageFormat.detect("\u0000\u0000\u0000\u0018ftypheic".getBytes(StandardCharsets.ISO_8859_1)))
                .isEqualTo(ImageFormat.HEIC);
    }

    @Test
    void 이미지가_아니거나_너무_짧으면_null이다() {
        assertThat(ImageFormat.detect("<html><body>hi</body></html>".getBytes(StandardCharsets.US_ASCII))).isNull();
        assertThat(ImageFormat.detect(new byte[] {(byte) 0xFF, (byte) 0xD8})).isNull();
        assertThat(ImageFormat.detect(null)).isNull();
    }
}
