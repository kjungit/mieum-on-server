package org.example.mieumonserver.domain.user.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.example.mieumonserver.global.common.BaseEntity;

@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User extends BaseEntity {

    public static final String WITHDRAWN_EMAIL_PREFIX = "withdrawn:";
    public static final String WITHDRAWN_NICKNAME = "탈퇴회원";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "email", nullable = false, unique = true)
    private String email;

    @Column(name = "password")
    private String password;

    @Column(name = "nickname", nullable = false)
    private String nickname;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private UserStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private UserRole role;

    @Column(name = "withdrawn_at")
    private LocalDateTime withdrawnAt;

    /** role을 지정하지 않으면 일반 사용자다 — 회원가입은 항상 이 경로로 들어온다. */
    @Builder
    private User(String email, String password, String nickname, UserRole role) {
        this.email = email;
        this.password = password;
        this.nickname = nickname;
        this.status = UserStatus.ACTIVE;
        this.role = role != null ? role : UserRole.USER;
    }

    public void changePassword(String encodedPassword) {
        this.password = encodedPassword;
    }

    public void changeNickname(String nickname) {
        this.nickname = nickname;
    }

    /**
     * 탈퇴하는 순간 이메일·닉네임·비밀번호를 비식별화한다 — 행은 보관기간 동안 남지만, 같은 이메일로
     * 바로 다시 가입할 수 있어야 한다(기획서 v1 §11.1 이슈#13). 대체 이메일에는 {@code @}가 없어
     * 회원가입 검증({@code @Email})을 통과할 수 없으므로 실제 이메일과 UNIQUE 충돌이 나지 않는다.
     */
    public void withdraw() {
        this.status = UserStatus.WITHDRAWN;
        this.withdrawnAt = LocalDateTime.now();
        this.email = WITHDRAWN_EMAIL_PREFIX + this.id;
        this.nickname = WITHDRAWN_NICKNAME;
        this.password = null;
    }

    public boolean isWithdrawn() {
        return this.status == UserStatus.WITHDRAWN;
    }
}
