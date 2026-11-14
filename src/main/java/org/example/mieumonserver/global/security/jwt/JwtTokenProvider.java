package org.example.mieumonserver.global.security.jwt;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class JwtTokenProvider {

    private static final String CLAIM_TYPE = "type";
    private static final String CLAIM_ROLE = "role";
    private static final String TOKEN_TYPE_ACCESS = "access";
    private static final String TOKEN_TYPE_REFRESH = "refresh";

    private final SecretKey key;
    private final long accessTokenExpirationMs;
    private final long refreshTokenExpirationMs;

    public JwtTokenProvider(
            @Value("${jwt.secret}") String secret,
            @Value("${jwt.access-token-expiration-ms}") long accessTokenExpirationMs,
            @Value("${jwt.refresh-token-expiration-ms}") long refreshTokenExpirationMs) {
        // 시크릿이 비어 있으면 Keys.hmacShaKeyFor가 원인을 알기 어려운 예외를 던진다 —
        // 설정 누락이라는 걸 기동 시점에 바로 알 수 있게 먼저 검사한다.
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET 환경변수가 설정되지 않았습니다.");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessTokenExpirationMs = accessTokenExpirationMs;
        this.refreshTokenExpirationMs = refreshTokenExpirationMs;
    }

    /**
     * 역할은 enum이 아니라 문자열로 받는다 — global 패키지는 domain 타입을 몰라야 한다
     * (global/ai/AiExplanationPrompt의 기존 방침과 같다).
     *
     * <p>인가 판단을 요청마다 DB 조회 없이 하려고 역할을 토큰에 싣는다. 대신 역할 변경은
     * access 토큰이 만료된 뒤에 반영된다.
     */
    public String generateAccessToken(Long userId, String role) {
        return generateToken(userId, TOKEN_TYPE_ACCESS, accessTokenExpirationMs, role);
    }

    /**
     * refresh 토큰에는 고유 식별자(jti)를 넣는다. 클레임이 초 단위 시각뿐이라 같은 사용자가
     * 같은 초에 두 번 발급받으면 토큰 문자열이 완전히 같아지고, 저장소의 token_hash 유니크
     * 제약에 걸린다(재로그인·즉시 재발급에서 실제로 발생).
     */
    public String generateRefreshToken(Long userId) {
        return generateToken(userId, TOKEN_TYPE_REFRESH, refreshTokenExpirationMs, null);
    }

    private String generateToken(Long userId, String tokenType, long expirationMs, String role) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + expirationMs);
        var builder = Jwts.builder()
                .subject(String.valueOf(userId))
                .claim(CLAIM_TYPE, tokenType);
        if (role != null) {
            builder = builder.claim(CLAIM_ROLE, role);
        }
        if (TOKEN_TYPE_REFRESH.equals(tokenType)) {
            builder = builder.id(UUID.randomUUID().toString());
        }
        return builder
                .issuedAt(now)
                .expiration(expiry)
                .signWith(key)
                .compact();
    }

    public Long getUserId(String token) {
        Claims claims = parseClaims(token);
        return Long.valueOf(claims.getSubject());
    }

    public String getRole(String token) {
        return parseClaims(token).get(CLAIM_ROLE, String.class);
    }

    /** 저장소에 만료 시각을 함께 남기려고 토큰이 스스로 들고 있는 값을 그대로 꺼낸다. */
    public Instant getExpiration(String token) {
        return parseClaims(token).getExpiration().toInstant();
    }

    /**
     * access 토큰으로만 API를 호출할 수 있게 한다. 예전에는 서명·만료만 검사해서
     * 유효기간 14일짜리 refresh 토큰으로도 모든 API가 호출됐다.
     */
    public boolean validateAccessToken(String token) {
        return validateToken(token, TOKEN_TYPE_ACCESS);
    }

    public boolean validateRefreshToken(String token) {
        return validateToken(token, TOKEN_TYPE_REFRESH);
    }

    private boolean validateToken(String token, String expectedType) {
        try {
            return expectedType.equals(parseClaims(token).get(CLAIM_TYPE, String.class));
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
