package org.example.mieumonserver.global.security;

import org.example.mieumonserver.global.security.jwt.JwtAuthenticationFilter;
import org.example.mieumonserver.global.ratelimit.RateLimitFilter;
import org.example.mieumonserver.global.ratelimit.RateLimitProperties;
import org.example.mieumonserver.global.security.jwt.JwtTokenProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import tools.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfigurationSource;

@Configuration
@EnableConfigurationProperties(RateLimitProperties.class)
public class SecurityConfig {

    private static final String ADMIN = "ADMIN";

    // /uploads/**는 업로드된 이미지 정적 서빙 경로다(global.config.WebConfig) — 이미지 URL은
    // 프론트의 <img>로 로드되므로 Authorization 헤더를 실을 수 없어 인증 대상에서 제외한다.
    private static final String[] PERMIT_ALL_PATTERNS = {"/api/auth/**", "/uploads/**", "/actuator/health"};

    /**
     * 운영 데이터 쓰기는 ADMIN만 한다. 분석 규칙은 기획서 v1 §11.1 이슈#3이 "운영자가 값을
     * 수정"으로 정했고, 성분·별칭·근거는 알레르기 판정의 근거라 일반 사용자가 바꿀 수 있으면
     * 경고가 누락될 수 있다. 재색인은 외부 임베딩 호출 비용이 든다.
     *
     * <p>조회(GET)는 막지 않으므로 메서드까지 함께 지정한다.
     */
    private static final String[] ADMIN_WRITE_PATTERNS = {
        "/api/ingredients/**", "/api/ingredient-rules/**", "/api/nutrition-thresholds/**", "/api/products/**"
    };

    private final JwtTokenProvider jwtTokenProvider;
    private final JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint;
    private final JwtAccessDeniedHandler jwtAccessDeniedHandler;
    private final CorsConfigurationSource corsConfigurationSource;
    private final RateLimitProperties rateLimitProperties;
    private final ObjectMapper objectMapper;

    public SecurityConfig(
            JwtTokenProvider jwtTokenProvider,
            JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint,
            JwtAccessDeniedHandler jwtAccessDeniedHandler,
            CorsConfigurationSource corsConfigurationSource,
            RateLimitProperties rateLimitProperties,
            ObjectMapper objectMapper) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.jwtAuthenticationEntryPoint = jwtAuthenticationEntryPoint;
        this.jwtAccessDeniedHandler = jwtAccessDeniedHandler;
        this.corsConfigurationSource = corsConfigurationSource;
        this.rateLimitProperties = rateLimitProperties;
        this.objectMapper = objectMapper;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.cors(cors -> cors.configurationSource(corsConfigurationSource))
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth.requestMatchers(PERMIT_ALL_PATTERNS)
                        .permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/chat/reindex")
                        .hasRole(ADMIN)
                        .requestMatchers(HttpMethod.POST, ADMIN_WRITE_PATTERNS)
                        .hasRole(ADMIN)
                        .requestMatchers(HttpMethod.PUT, ADMIN_WRITE_PATTERNS)
                        .hasRole(ADMIN)
                        .requestMatchers(HttpMethod.DELETE, ADMIN_WRITE_PATTERNS)
                        .hasRole(ADMIN)
                        .anyRequest()
                        .authenticated())
                .exceptionHandling(eh -> eh.authenticationEntryPoint(jwtAuthenticationEntryPoint)
                        .accessDeniedHandler(jwtAccessDeniedHandler))
                .addFilterBefore(
                        new JwtAuthenticationFilter(jwtTokenProvider), UsernamePasswordAuthenticationFilter.class);
        if (rateLimitProperties.enabled()) {
            // JWT 필터 뒤 — 인증된 요청은 사용자별로 세야 한다.
            http.addFilterAfter(new RateLimitFilter(rateLimitProperties, objectMapper), JwtAuthenticationFilter.class);
        }
        return http.build();
    }
}
