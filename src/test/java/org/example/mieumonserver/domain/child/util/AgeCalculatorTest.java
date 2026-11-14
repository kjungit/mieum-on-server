package org.example.mieumonserver.domain.child.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class AgeCalculatorTest {

    @Test
    void 생일_당일이면_월령은_0개월이다() {
        assertThat(AgeCalculator.calculateAgeMonths(LocalDate.now())).isZero();
    }

    @Test
    void N개월_전_생일이면_월령은_N이다() {
        LocalDate birthDate = LocalDate.now().minusMonths(11);

        assertThat(AgeCalculator.calculateAgeMonths(birthDate)).isEqualTo(11);
    }

    @Test
    void 다음_생일_전날이면_아직_이전_개월_수다() {
        LocalDate birthDate = LocalDate.now().minusMonths(11).plusDays(1);

        assertThat(AgeCalculator.calculateAgeMonths(birthDate)).isEqualTo(10);
    }

    @Test
    void 일년_일개월_전_생일이면_13개월이다() {
        LocalDate birthDate = LocalDate.now().minusYears(1).minusMonths(1);

        assertThat(AgeCalculator.calculateAgeMonths(birthDate)).isEqualTo(13);
    }
}
