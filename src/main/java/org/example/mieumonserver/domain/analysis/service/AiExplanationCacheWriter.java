package org.example.mieumonserver.domain.analysis.service;

import java.util.Optional;
import org.example.mieumonserver.domain.analysis.entity.AiExplanation;
import org.example.mieumonserver.domain.analysis.repository.AiExplanationRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * AI 설명 캐시 저장. 같은 분석 조건의 요청이 거의 동시에 들어오면 둘 다 캐시 미스로 보고 같은
 * {@code analysis_hash}로 저장을 시도한다 — 진 쪽은 예외 대신 빈 값을 받아 먼저 저장된 설명을 다시
 * 읽는다. 트랜잭션을 여기서 열지 않는 이유는 {@code ChatAnswerCacheWriter}와 같다(유니크 위반이
 * 참여 중인 트랜잭션을 rollback-only로 만들어 커밋 시점에 {@code UnexpectedRollbackException}이 난다).
 */
@Service
public class AiExplanationCacheWriter {

    private final AiExplanationRepository aiExplanationRepository;

    public AiExplanationCacheWriter(AiExplanationRepository aiExplanationRepository) {
        this.aiExplanationRepository = aiExplanationRepository;
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public Optional<AiExplanation> saveIfAbsent(AiExplanation explanation) {
        try {
            return Optional.of(aiExplanationRepository.save(explanation));
        } catch (DataIntegrityViolationException e) {
            return Optional.empty();
        }
    }
}
