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

    @Test
    void 대괄호로_감싼_부재료는_최상위_원재료로_올리지_않는다() {
        assertThat(IngredientTextParser.parse("설탕, 고추장[물엿, 소맥분(밀:미국산)], 소금"))
                .containsExactly("설탕", "고추장[물엿, 소맥분(밀:미국산)]", "소금");
    }

    @Test
    void 소괄호_안의_쉼표로는_분리하지_않는다() {
        assertThat(IngredientTextParser.parse("혼합양념(대두, 밀),정제수"))
                .containsExactly("혼합양념(대두, 밀)", "정제수");
    }

    @Test
    void 괄호가_닫히지_않아도_남은_텍스트를_한_항목으로_돌려준다() {
        assertThat(IngredientTextParser.parse("설탕, 고추장(물엿, 소맥분"))
                .containsExactly("설탕", "고추장(물엿, 소맥분");
    }

    @Test
    void 여는_괄호_없이_닫는_괄호만_와도_이후_항목을_계속_분리한다() {
        assertThat(IngredientTextParser.parse("설탕), 우유, 소금")).containsExactly("설탕)", "우유", "소금");
    }
}
