package org.example.mieumonserver.global.oauth;

/**
 * 소셜 로그인 벤더(카카오/구글 등) 추상화. 벤더가 정해지면 이 인터페이스의 구현체만
 * 추가하면 된다 — {@link org.example.mieumonserver.domain.user.entity.OauthProvider}의
 * 이름과 일치하는 빈 이름으로 등록해 domain/user가 provider별로 조회한다.
 */
public interface OAuth2Client {

    /**
     * 사용자를 벤더의 로그인/동의 화면으로 보낼 인가 URL을 만든다.
     */
    String buildAuthorizationUrl(String state, String redirectUri);

    /**
     * 인가 코드로 사용자 정보를 조회한다.
     */
    OAuthUserInfo fetchUserInfo(String authorizationCode, String redirectUri);
}
