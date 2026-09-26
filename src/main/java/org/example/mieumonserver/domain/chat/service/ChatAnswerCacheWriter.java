package org.example.mieumonserver.domain.chat.service;

import org.example.mieumonserver.domain.chat.entity.ChatAnswerCache;
import org.example.mieumonserver.domain.chat.repository.ChatAnswerCacheRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 답변 캐시 저장을 {@link ChatQueryService#ask}의 트랜잭션과 분리한다. 같은 질문이 거의 동시에
 * 두 번 들어오면 둘 다 캐시 미스로 보고 같은 {@code question_hash}로 저장을 시도할 수 있는데,
 * Postgres는 유니크 제약 위반 이후 같은 트랜잭션의 나머지 쿼리를 전부 거부한다 — 저장 시도를
 * {@code REQUIRES_NEW}로 격리해야 위반이 나도 호출자의 트랜잭션(분석 결과 조회 등)이 함께
 * 죽지 않는다. 저장에 지면(이미 다른 요청이 먼저 저장했으면) 예외를 삼킨다 — 지금 요청이 만든
 * 답변은 그 자체로 유효해서 그대로 응답하면 되고, 중복 행만 막으면 된다.
 */
@Service
public class ChatAnswerCacheWriter {

    private final ChatAnswerCacheRepository chatAnswerCacheRepository;

    public ChatAnswerCacheWriter(ChatAnswerCacheRepository chatAnswerCacheRepository) {
        this.chatAnswerCacheRepository = chatAnswerCacheRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void saveIfAbsent(ChatAnswerCache cache) {
        try {
            chatAnswerCacheRepository.save(cache);
        } catch (DataIntegrityViolationException e) {
            // 동시 요청이 먼저 같은 question_hash를 저장했다 — 중복 저장만 막으면 되므로 무시한다.
        }
    }
}
