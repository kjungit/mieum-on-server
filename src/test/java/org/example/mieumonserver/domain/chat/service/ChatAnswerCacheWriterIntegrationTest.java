package org.example.mieumonserver.domain.chat.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import org.example.mieumonserver.domain.chat.entity.ChatAnswerCache;
import org.example.mieumonserver.domain.chat.entity.ChatIntent;
import org.example.mieumonserver.domain.chat.repository.ChatAnswerCacheRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * 목 기반 {@link ChatAnswerCacheWriterTest}는 예외를 삼키는지만 본다. 실제 DB에서는 유니크 제약
 * 위반이 트랜잭션을 rollback-only로 만들 수 있어서, 커밋 시점에 다른 예외로 새어 나오지 않는지를
 * 트랜잭션 경계까지 포함해 확인한다 — 그래서 클래스 레벨 {@code @Transactional}을 달지 않는다.
 */
@SpringBootTest
class ChatAnswerCacheWriterIntegrationTest {

    @Autowired
    private ChatAnswerCacheWriter chatAnswerCacheWriter;

    @Autowired
    private ChatAnswerCacheRepository chatAnswerCacheRepository;

    @AfterEach
    void tearDown() {
        chatAnswerCacheRepository.deleteAll();
    }

    @Test
    void 같은_해시가_이미_저장돼_있어도_예외_없이_넘어간다() {
        chatAnswerCacheWriter.saveIfAbsent(cache("먼저 저장된 답변"));

        assertThatCode(() -> chatAnswerCacheWriter.saveIfAbsent(cache("늦게 도착한 답변")))
                .doesNotThrowAnyException();
        assertThat(chatAnswerCacheRepository.findByQuestionHash("same-hash"))
                .get()
                .extracting(ChatAnswerCache::getAnswerText)
                .isEqualTo("먼저 저장된 답변");
    }

    private ChatAnswerCache cache(String answer) {
        return ChatAnswerCache.builder()
                .questionHash("same-hash")
                .intent(ChatIntent.KNOWLEDGE)
                .userId(1L)
                .answerText(answer)
                .build();
    }
}
