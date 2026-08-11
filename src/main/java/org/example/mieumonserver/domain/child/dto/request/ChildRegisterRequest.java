package org.example.mieumonserver.domain.child.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import org.example.mieumonserver.domain.child.entity.Gender;

public record ChildRegisterRequest(
        @NotBlank @Size(max = 20) String name,
        @NotNull @PastOrPresent LocalDate birthDate,
        Gender gender) {}
