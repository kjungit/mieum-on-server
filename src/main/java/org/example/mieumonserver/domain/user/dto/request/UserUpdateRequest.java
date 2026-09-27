package org.example.mieumonserver.domain.user.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 닉네임 제약은 회원가입({@link SignUpRequest})과 같다. */
public record UserUpdateRequest(@NotBlank @Size(max = 20) String nickname) {}
