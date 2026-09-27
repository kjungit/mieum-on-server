package org.example.mieumonserver.domain.user.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 새 비밀번호 제약은 회원가입({@link SignUpRequest})과 같다. */
public record PasswordChangeRequest(
        @NotBlank String currentPassword, @NotBlank @Size(min = 8, max = 64) String newPassword) {}
