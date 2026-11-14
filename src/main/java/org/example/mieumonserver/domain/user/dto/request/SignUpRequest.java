package org.example.mieumonserver.domain.user.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record SignUpRequest(
        @NotBlank @Email String email,
        @NotBlank @Size(min = 8, max = 64) String password,
        @NotBlank @Size(max = 20) String nickname,
        /** 본인 프로필의 생년월일이 된다. 만 14세 미만 확인에도 쓴다(AuthService). */
        @NotNull @Past LocalDate birthDate) {}
