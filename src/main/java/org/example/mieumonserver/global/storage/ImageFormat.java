package org.example.mieumonserver.global.storage;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * 업로드 이미지의 실제 형식. 클라이언트가 보낸 파일명·Content-Type은 믿지 않고 파일 앞부분의 시그니처로
 * 정한다 — 파일명 확장자를 그대로 쓰면 JPEG 안에 HTML을 넣은 파일을 {@code .html}로 올려 {@code /uploads/**}에서
 * {@code text/html}로 서빙되게 할 수 있다(API 도메인에 피싱 페이지 호스팅). 여기 없는 형식은 받지 않는다.
 */
public enum ImageFormat {
    JPEG("jpg"),
    PNG("png"),
    WEBP("webp"),
    HEIC("heic");

    /** 시그니처 판정에 필요한 최소 바이트 수. */
    public static final int HEADER_LENGTH = 12;

    private final String extension;

    ImageFormat(String extension) {
        this.extension = extension;
    }

    public String extension() {
        return extension;
    }

    /** 앞 {@value #HEADER_LENGTH}바이트로 형식을 가린다. 모르는 형식이면 null. */
    public static ImageFormat detect(byte[] head) {
        if (head == null || head.length < HEADER_LENGTH) {
            return null;
        }
        if ((head[0] & 0xFF) == 0xFF && (head[1] & 0xFF) == 0xD8 && (head[2] & 0xFF) == 0xFF) {
            return JPEG;
        }
        if ((head[0] & 0xFF) == 0x89 && head[1] == 'P' && head[2] == 'N' && head[3] == 'G') {
            return PNG;
        }
        if (ascii(head, 0, 4).equals("RIFF") && ascii(head, 8, 12).equals("WEBP")) {
            return WEBP;
        }
        if (ascii(head, 4, 8).equals("ftyp")) {
            String brand = ascii(head, 8, 12);
            if (brand.startsWith("hei") || brand.equals("mif1") || brand.equals("msf1")) {
                return HEIC;
            }
        }
        return null;
    }

    private static String ascii(byte[] bytes, int from, int to) {
        return new String(Arrays.copyOfRange(bytes, from, to), StandardCharsets.US_ASCII);
    }
}
