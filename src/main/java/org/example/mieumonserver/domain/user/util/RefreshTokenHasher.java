package org.example.mieumonserver.domain.user.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * refresh 토큰 저장용 해시. {@code domain/analysis/util/AnalysisHasher}와 동일한 패턴(SHA-256)이지만
 * 용도가 달라 따로 둔다 — 이쪽은 캐시 키가 아니라 <b>토큰 원문을 DB에 남기지 않기 위한</b> 것이다.
 *
 * <p>비밀번호와 달리 salt 없는 SHA-256을 쓴다. refresh 토큰은 사람이 고른 값이 아니라 서명된
 * 고엔트로피 문자열이라 사전 공격 대상이 아니고, 조회할 때 같은 값으로 바로 찾아야 한다.
 */
public final class RefreshTokenHasher {

    private RefreshTokenHasher() {}

    public static String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 알고리즘을 사용할 수 없습니다.", e);
        }
    }
}
