package org.example.mieumonserver.domain.analysis.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.example.mieumonserver.domain.child.entity.ProfileRelation;
import org.junit.jupiter.api.Test;

class AnalysisSubjectTest {

    @Test
    void 본인은_이름_없이_만_나이로_아이는_이름과_개월로_적는다() {
        assertThat(AnalysisSubject.describe("준", ProfileRelation.SELF, 35 * 12 + 4)).isEqualTo("사용자 본인(만 35세)");
        assertThat(AnalysisSubject.describe("서준", ProfileRelation.CHILD, 14)).isEqualTo("아이 서준(14개월)");
        assertThat(AnalysisSubject.describe("어머니", ProfileRelation.FAMILY, 70 * 12)).isEqualTo("가족 어머니(만 70세)");
    }

    @Test
    void 아이도_36개월부터는_만_나이다() {
        assertThat(AnalysisSubject.describe("서준", ProfileRelation.CHILD, 36)).isEqualTo("아이 서준(만 3세)");
    }
}
