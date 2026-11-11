package org.example.mieumonserver.global.ratelimit;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.example.mieumonserver.global.exception.ErrorResponse;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

/**
 * 비용이 드는 경로와 로그인·가입에 호출 제한을 건다. JWT 필터 뒤에 두어 인증된 요청은 사용자 ID로, 나머지는
 * IP로 센다. 넘으면 429(C007)를 {@link ErrorResponse} 형식으로 돌려준다 — 클라이언트가 다른 오류와 같은 코드로
 * 처리할 수 있게 한다. 리버스 프록시 뒤에서는 {@code forward-headers-strategy: framework}가 X-Forwarded-For를
 * {@code getRemoteAddr()}에 반영한다.
 */
public class RateLimitFilter extends OncePerRequestFilter {

    private final RateLimitProperties properties;
    private final RequestRateLimiter limiter;
    private final ObjectMapper objectMapper;

    public RateLimitFilter(RateLimitProperties properties, ObjectMapper objectMapper) {
        this(properties, new RequestRateLimiter(Duration.ofMinutes(1)), objectMapper);
    }

    RateLimitFilter(RateLimitProperties properties, RequestRateLimiter limiter, ObjectMapper objectMapper) {
        this.properties = properties;
        this.limiter = limiter;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Rule rule = match(request);
        if (rule != null && !limiter.tryAcquire(rule.bucket + ":" + subject(request), rule.limit)) {
            reject(response);
            return;
        }
        chain.doFilter(request, response);
    }

    private Rule match(HttpServletRequest request) {
        String path = request.getRequestURI();
        String method = request.getMethod();
        if ("POST".equals(method) && (path.equals("/api/auth/login") || path.equals("/api/auth/signup"))) {
            return new Rule("auth", properties.authPerMinute());
        }
        if ("POST".equals(method) && path.equals("/api/chat")) {
            return new Rule("chat", properties.chatPerMinute());
        }
        if ("GET".equals(method) && path.equals("/api/analysis/explanation")) {
            return new Rule("explanation", properties.explanationPerMinute());
        }
        if ("POST".equals(method) && path.equals("/api/ocr/scans")) {
            return new Rule("ocr", properties.ocrPerMinute());
        }
        if ("GET".equals(method) && path.equals("/api/products") && StringUtils.hasText(request.getParameter("barcode"))) {
            return new Rule("barcode", properties.barcodePerMinute());
        }
        return null;
    }

    /** 인증된 요청은 사용자 ID, 아니면 IP. 로그인·가입은 토큰이 없으니 항상 IP다. */
    private static String subject(HttpServletRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated() && authentication.getPrincipal() instanceof Long userId) {
            return "user:" + userId;
        }
        return "ip:" + request.getRemoteAddr();
    }

    private void reject(HttpServletResponse response) throws IOException {
        ErrorCode code = ErrorCode.TOO_MANY_REQUESTS;
        response.setStatus(code.getStatus().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(ErrorResponse.of(code)));
    }

    private record Rule(String bucket, int limit) {}
}
