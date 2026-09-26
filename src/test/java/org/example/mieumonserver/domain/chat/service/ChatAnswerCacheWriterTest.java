package org.example.mieumonserver.domain.chat.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

import org.example.mieumonserver.domain.chat.entity.ChatAnswerCache;
import org.example.mieumonserver.domain.chat.entity.ChatIntent;
import org.example.mieumonserver.domain.chat.repository.ChatAnswerCacheRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
class ChatAnswerCacheWriterTest {

    @Mock
    private ChatAnswerCacheRepository chatAnswerCacheRepository;

    private ChatAnswerCacheWriter chatAnswerCacheWriter;

    private ChatAnswerCache cache() {
        return ChatAnswerCache.builder()
                .questionHash("hash")
                .intent(ChatIntent.KNOWLEDGE)
                .userId(1L)
                .answerText("답변")
                .citedChunkIds("")
                .build();
    }

    @Test
    void 정상_저장은_그대로_위임한다() {
        chatAnswerCacheWriter = new ChatAnswerCacheWriter(chatAnswerCacheRepository);

        chatAnswerCacheWriter.saveIfAbsent(cache());

        verify(chatAnswerCacheRepository).save(any(ChatAnswerCache.class));
    }

    /**
     * 동시 요청이 같은 question_hash로 먼저 저장해 유니크 제약 위반이 나는 경우를 재현한다 —
     * 예외가 호출자(ChatQueryService.ask())까지 올라가면 안 되고 조용히 무시돼야 한다.
     */
    @Test
    void 유니크_제약_위반은_예외_없이_무시한다() {
        chatAnswerCacheWriter = new ChatAnswerCacheWriter(chatAnswerCacheRepository);
        doThrow(new DataIntegrityViolationException("duplicate question_hash"))
                .when(chatAnswerCacheRepository)
                .save(any(ChatAnswerCache.class));

        chatAnswerCacheWriter.saveIfAbsent(cache());
    }
}
