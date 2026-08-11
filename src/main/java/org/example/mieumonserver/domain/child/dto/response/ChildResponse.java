package org.example.mieumonserver.domain.child.dto.response;

import java.time.LocalDate;
import org.example.mieumonserver.domain.child.entity.Child;
import org.example.mieumonserver.domain.child.entity.Gender;

public record ChildResponse(Long id, String name, LocalDate birthDate, int ageMonths, Gender gender) {

    public static ChildResponse from(Child child, int ageMonths) {
        return new ChildResponse(child.getId(), child.getName(), child.getBirthDate(), ageMonths, child.getGender());
    }
}
