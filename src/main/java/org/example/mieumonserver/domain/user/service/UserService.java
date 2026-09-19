package org.example.mieumonserver.domain.user.service;

import org.example.mieumonserver.domain.user.entity.User;
import org.example.mieumonserver.domain.user.repository.RefreshTokenRepository;
import org.example.mieumonserver.domain.user.repository.UserRepository;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;

    public UserService(UserRepository userRepository, RefreshTokenRepository refreshTokenRepository) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
    }

    /**
     * 물리 삭제하지 않는다 — 상태만 WITHDRAWN으로 바꾸고 탈퇴 시각을 남기는 소프트 삭제다
     * (기획서 v1 §11.1 이슈#2, domain/user/CLAUDE.md). 보관 기간이 지난 데이터 파기는
     * 별도 스케줄러가 맡는다.
     *
     * <p>탈퇴 즉시 세션을 끊기 위해 발급해둔 refresh 토큰을 전부 지운다. 이미 나간 access
     * 토큰은 만료까지 유효하지만, 로그인 경로에서 WITHDRAWN을 막고 있어 재발급되지 않는다.
     */
    @Transactional
    public void withdraw(Long userId) {
        User user = userRepository.findById(userId).orElseThrow(() -> new BusinessException(ErrorCode.ENTITY_NOT_FOUND));
        if (user.isWithdrawn()) {
            throw new BusinessException(ErrorCode.WITHDRAWN_USER);
        }
        user.withdraw();
        refreshTokenRepository.deleteAllByUserId(userId);
    }
}
