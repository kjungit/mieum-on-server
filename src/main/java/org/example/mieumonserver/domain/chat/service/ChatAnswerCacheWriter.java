package org.example.mieumonserver.domain.chat.service;

import org.example.mieumonserver.domain.chat.entity.ChatAnswerCache;
import org.example.mieumonserver.domain.chat.repository.ChatAnswerCacheRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 답변 캐시 저장을 호출자의 트랜잭션과 분리한다. 같은 질문이 거의 동시에 두 번 들어오면 둘 다 캐시
 * 미스로 보고 같은 {@code question_hash}로 저장을 시도할 수 있다. 저장에 지면(이미 다른 요청이 먼저
 * 저장했으면) 예외를 삼킨다 — 지금 요청이 만든 답변은 그 자체로 유효해서 그대로 응답하면 되고,
 * 중복 행만 막으면 된다.
 *
 * <p><b>REQUIRES_NEW가 아니라 NOT_SUPPORTED인 이유</b>: 이 메서드가 트랜잭션을 열면 {@code save()}가
 * 그 트랜잭션에 참여하고, 유니크 위반이 나는 순간 트랜잭션이 rollback-only로 표시된다. 예외를 잡아도
 * 커밋 시점에 {@code UnexpectedRollbackException}이 새어 나와 결국 500이 된다(PostgreSQL에서 재현,
 * {@code ChatAnswerCacheWriterIntegrationTest}). 트랜잭션 없이 호출하면 {@code save()}가 자기
 * 트랜잭션을 열고 스스로 롤백한 뒤 예외만 던지므로 여기서 깔끔하게 잡힌다. 호출자에게 트랜잭션이
 * 있어도 일시 중단되므로 호출자의 트랜잭션도 오염되지 않는다.
 */
@Service
public class ChatAnswerCacheWriter {

    private final ChatAnswerCacheRepository chatAnswerCacheRepository;

    public ChatAnswerCacheWriter(ChatAnswerCacheRepository chatAnswerCacheRepository) {
        this.chatAnswerCacheRepository = chatAnswerCacheRepository;
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void saveIfAbsent(ChatAnswerCache cache) {
        try {
            chatAnswerCacheRepository.save(cache);
        } catch (DataIntegrityViolationException e) {
            // 동시 요청이 먼저 같은 question_hash를 저장했다 — 중복 저장만 막으면 되므로 무시한다.
        }
    }
}
