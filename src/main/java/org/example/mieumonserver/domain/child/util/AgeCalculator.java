package org.example.mieumonserver.domain.child.util;

import java.time.LocalDate;
import java.time.Period;

/**
 * 월령은 저장하지 않고 매 요청 시 birthDate 기준으로 계산한다 — domain/child/CLAUDE.md 결정.
 */
public final class AgeCalculator {

    private AgeCalculator() {}

    public static int calculateAgeMonths(LocalDate birthDate) {
        return (int) Period.between(birthDate, LocalDate.now()).toTotalMonths();
    }
}
