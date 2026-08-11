package org.example.mieumonserver.domain.ocr.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class IngredientTextParserTest {

    @Test
    void 쉼표로_구분된_원재료를_분리한다() {
        assertThat(IngredientTextParser.parse("정제수,우유,설탕")).containsExactly("정제수", "우유", "설탕");
    }

    @Test
    void 한글_쉼표로도_분리한다() {
        assertThat(IngredientTextParser.parse("정제수、우유、설탕")).containsExactly("정제수", "우유", "설탕");
    }

    @Test
    void 앞뒤_공백을_제거한다() {
        assertThat(IngredientTextParser.parse(" 정제수 , 우유 , 설탕 ")).containsExactly("정제수", "우유", "설탕");
    }

    @Test
    void 빈_토큰은_제외한다() {
        assertThat(IngredientTextParser.parse("정제수,,우유,")).containsExactly("정제수", "우유");
    }

    @Test
    void 빈_문자열이면_빈_목록을_반환한다() {
        assertThat(IngredientTextParser.parse("")).isEqualTo(List.of());
        assertThat(IngredientTextParser.parse(null)).isEqualTo(List.of());
    }
}
