package org.example.mieumonserver.domain.chat.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.example.mieumonserver.domain.chat.entity.ChatIntent;
import org.junit.jupiter.api.Test;

class ChatAnswerHasherTest {

    @Test
    void 같은_입력이면_같은_해시를_반환한다() {
        String hash1 = ChatAnswerHasher.hash(ChatIntent.KNOWLEDGE, "msg가 뭐야?", null);
        String hash2 = ChatAnswerHasher.hash(ChatIntent.KNOWLEDGE, "msg가 뭐야?", null);

        assertThat(hash1).isEqualTo(hash2);
    }

    @Test
    void 질문이_다르면_다른_해시다() {
        String hash1 = ChatAnswerHasher.hash(ChatIntent.KNOWLEDGE, "msg가 뭐야?", null);
        String hash2 = ChatAnswerHasher.hash(ChatIntent.KNOWLEDGE, "나트륨이 뭐야?", null);

        assertThat(hash1).isNotEqualTo(hash2);
    }

    @Test
    void 분석_결과_해시가_다르면_같은_질문이어도_다른_해시다() {
        String hash1 = ChatAnswerHasher.hash(ChatIntent.PERSONALIZED, "먹여도 돼?", "analysis-hash-1");
        String hash2 = ChatAnswerHasher.hash(ChatIntent.PERSONALIZED, "먹여도 돼?", "analysis-hash-2");

        assertThat(hash1).isNotEqualTo(hash2);
    }

    @Test
    void 공백_차이는_정규화_후_같은_문자열로_취급한다() {
        assertThat(ChatAnswerHasher.normalize("  MSG가   뭐야?  ")).isEqualTo("msg가 뭐야?");
    }
}
