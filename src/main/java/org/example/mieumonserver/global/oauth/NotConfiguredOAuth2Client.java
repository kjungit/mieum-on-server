package org.example.mieumonserver.global.oauth;

import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;

/**
 * 벤더 계정/키가 아직 없는 provider의 기본 구현체. 앱은 정상 기동하지만 실제로 호출하면
 * 설정이 안 되어 있다는 걸 명확히 알려준다. {@code @Component}가 아니라 provider마다
 * 별도 인스턴스(이름)로 등록해야 해서 {@link OAuth2ClientConfig}에서 직접 생성한다.
 */
public class NotConfiguredOAuth2Client implements OAuth2Client {

    private final String providerDisplayName;

    public NotConfiguredOAuth2Client(String providerDisplayName) {
        this.providerDisplayName = providerDisplayName;
    }

    @Override
    public String buildAuthorizationUrl(String state, String redirectUri) {
        throw notConfigured();
    }

    @Override
    public OAuthUserInfo fetchUserInfo(String authorizationCode, String redirectUri) {
        throw notConfigured();
    }

    private BusinessException notConfigured() {
        return new BusinessException(
                ErrorCode.EXTERNAL_API_UNAVAILABLE, providerDisplayName + " 로그인 연동이 아직 설정되지 않았습니다.");
    }
}
