package org.example.mieumonserver.global.common;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * UTF-8 문자열의 SHA-256 소문자 hex. AI 설명/챗봇 캐시 키와 refresh 토큰 해시가 같은 계산을
 * 각자 복제하던 것을 모았다 — 이미 DB에 저장된 키와 호환돼야 하므로 인코딩(UTF-8)과 출력 형식
 * (소문자 hex)을 바꾸지 않는다.
 */
public final class Sha256 {

    private Sha256() {}

    public static String hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 알고리즘을 사용할 수 없습니다.", e);
        }
    }
}
