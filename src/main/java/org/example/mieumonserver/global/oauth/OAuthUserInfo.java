package org.example.mieumonserver.global.oauth;

public record OAuthUserInfo(String providerUserId, String email, boolean emailVerified, String nickname) {}
