package org.example.mieumonserver.domain.user.dto.response;

import org.example.mieumonserver.domain.user.entity.User;

public record SignUpResponse(Long id, String email, String nickname) {

    public static SignUpResponse from(User user) {
        return new SignUpResponse(user.getId(), user.getEmail(), user.getNickname());
    }
}
