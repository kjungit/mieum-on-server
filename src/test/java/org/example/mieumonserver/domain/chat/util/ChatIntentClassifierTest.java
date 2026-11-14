package org.example.mieumonserver.domain.chat.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.example.mieumonserver.domain.chat.entity.ChatIntent;
import org.junit.jupiter.api.Test;

class ChatIntentClassifierTest {

    @Test
    void 개인화_키워드가_없으면_지식_질문으로_분류한다() {
        assertThat(ChatIntentClassifier.classify("MSG가 뭐야?", null, null)).isEqualTo(ChatIntent.KNOWLEDGE);
    }

    @Test
    void 개인화_키워드가_있어도_아이_제품_컨텍스트가_없으면_컨텍스트_필요로_분류한다() {
        assertThat(ChatIntentClassifier.classify("우리 아이 먹여도 돼?", null, null)).isEqualTo(ChatIntent.NEEDS_CONTEXT);
    }

    @Test
    void 개인화_키워드가_있어도_아이_id만_있으면_컨텍스트_필요로_분류한다() {
        assertThat(ChatIntentClassifier.classify("우리 아이 먹여도 돼?", 1L, null)).isEqualTo(ChatIntent.NEEDS_CONTEXT);
    }

    @Test
    void 개인화_키워드와_아이_제품_컨텍스트가_모두_있으면_개인화_질문으로_분류한다() {
        assertThat(ChatIntentClassifier.classify("우리 아이 먹여도 돼?", 1L, 100L)).isEqualTo(ChatIntent.PERSONALIZED);
    }

    @Test
    void 위험_추천_키워드도_개인화_신호로_인식한다() {
        assertThat(ChatIntentClassifier.classify("이 제품 위험해?", 1L, 100L)).isEqualTo(ChatIntent.PERSONALIZED);
        assertThat(ChatIntentClassifier.classify("대체품 추천해줘", 1L, 100L)).isEqualTo(ChatIntent.PERSONALIZED);
    }

    @Test
    void 본인이_먹어도_되는지_묻는_표현도_개인화_신호로_인식한다() {
        assertThat(ChatIntentClassifier.classify("이거 내가 먹어도 돼?", 1L, 2L)).isEqualTo(ChatIntent.PERSONALIZED);
        assertThat(ChatIntentClassifier.classify("임신 중에 먹을 수 있나요", 1L, 2L)).isEqualTo(ChatIntent.PERSONALIZED);
    }
}
