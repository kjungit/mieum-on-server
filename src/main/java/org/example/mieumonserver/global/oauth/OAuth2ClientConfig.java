package org.example.mieumonserver.global.oauth;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * provider별 {@link OAuth2Client} 빈을 등록한다. 빈 이름을
 * {@code domain.user.entity.OauthProvider.name()}과 맞춰서 domain/user가 별도 enum
 * 매핑 없이 provider 이름으로 바로 조회할 수 있게 한다. 실제 벤더 키가 생기면 해당
 * {@code @Bean} 메서드의 내용만 실제 구현체로 바꾸면 된다.
 */
@Configuration
public class OAuth2ClientConfig {

    @Bean(name = "KAKAO")
    public OAuth2Client kakaoOAuth2Client() {
        return new NotConfiguredOAuth2Client("카카오");
    }

    @Bean(name = "GOOGLE")
    public OAuth2Client googleOAuth2Client() {
        return new NotConfiguredOAuth2Client("구글");
    }
}
