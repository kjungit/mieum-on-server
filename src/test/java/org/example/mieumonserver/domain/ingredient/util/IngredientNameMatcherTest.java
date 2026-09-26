package org.example.mieumonserver.domain.ingredient.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

class IngredientNameMatcherTest {

    private static final Map<String, Long> LOOKUP =
            Map.of("소맥분", 1L, "정제수", 2L, "볶은참깨", 3L, "소맥분(밀:미국산)", 4L);

    @Test
    void 정확히_일치하면_그대로_매칭한다() {
        assertThat(IngredientNameMatcher.find(LOOKUP, "정제수")).isEqualTo(2L);
    }

    @Test
    void 원문과_똑같은_별칭이_있으면_기본명보다_우선한다() {
        assertThat(IngredientNameMatcher.find(LOOKUP, "소맥분(밀:미국산)")).isEqualTo(4L);
    }

    @Test
    void 괄호에_원산지가_붙어도_기본명으로_매칭한다() {
        assertThat(IngredientNameMatcher.find(LOOKUP, "소맥분(밀:호주산)")).isEqualTo(1L);
    }

    @Test
    void 함량_표기가_붙어도_매칭한다() {
        assertThat(IngredientNameMatcher.find(LOOKUP, "정제수 90%")).isEqualTo(2L);
    }

    @Test
    void 공백이_섞여있어도_매칭한다() {
        assertThat(IngredientNameMatcher.find(LOOKUP, "볶은 참깨")).isEqualTo(3L);
    }

    @Test
    void 마스터에_없으면_null을_반환한다() {
        assertThat(IngredientNameMatcher.find(LOOKUP, "듣도보도못한재료")).isNull();
    }

    @Test
    void 비어있거나_null이면_null을_반환한다() {
        assertThat(IngredientNameMatcher.find(LOOKUP, null)).isNull();
        assertThat(IngredientNameMatcher.find(LOOKUP, "   ")).isNull();
    }

    @Test
    void 후보는_원문에_가까운_순서로_만든다() {
        assertThat(IngredientNameMatcher.candidates("볶은 참깨(국산)"))
                .containsExactly("볶은 참깨(국산)", "볶은 참깨", "볶은참깨(국산)", "볶은참깨");
    }
}
