package org.example.mieumonserver.domain.user.dto.response;

import java.util.List;
import org.example.mieumonserver.domain.user.entity.OauthProvider;
import org.example.mieumonserver.domain.user.entity.User;
import org.example.mieumonserver.domain.user.entity.UserRole;

/**
 * 내 정보. {@code hasPassword}는 비밀번호 변경 메뉴를 보여줄지 판단하는 데 쓴다 — 소셜 로그인 전용
 * 계정은 비밀번호가 없다. 비밀번호 해시 자체는 절대 내려주지 않는다.
 */
public record UserResponse(
        Long id, String email, String nickname, UserRole role, boolean hasPassword, List<OauthProvider> linkedProviders) {

    public static UserResponse of(User user, List<OauthProvider> linkedProviders) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getNickname(),
                user.getRole(),
                user.getPassword() != null,
                linkedProviders);
    }
}
