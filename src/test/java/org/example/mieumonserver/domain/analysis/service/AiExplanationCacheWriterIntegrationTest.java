package org.example.mieumonserver.domain.analysis.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.example.mieumonserver.domain.analysis.entity.AiExplanation;
import org.example.mieumonserver.domain.analysis.repository.AiExplanationRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * 유니크 위반이 트랜잭션 경계 밖으로 {@code UnexpectedRollbackException}으로 새지 않는지 실제 DB에
 * 대해 확인한다 — 그래서 클래스 레벨 {@code @Transactional}을 달지 않는다.
 */
@SpringBootTest
class AiExplanationCacheWriterIntegrationTest {

    @Autowired
    private AiExplanationCacheWriter aiExplanationCacheWriter;

    @Autowired
    private AiExplanationRepository aiExplanationRepository;

    @AfterEach
    void tearDown() {
        aiExplanationRepository.deleteAll();
    }

    @Test
    void 같은_해시가_이미_있으면_예외_없이_빈_값을_돌려준다() {
        assertThat(aiExplanationCacheWriter.saveIfAbsent(explanation("먼저 저장된 설명"))).isPresent();

        assertThat(aiExplanationCacheWriter.saveIfAbsent(explanation("늦게 만든 설명"))).isEmpty();
        assertThat(aiExplanationRepository.findByAnalysisHash("same-hash"))
                .get()
                .extracting(AiExplanation::getExplanationText)
                .isEqualTo("먼저 저장된 설명");
    }

    private AiExplanation explanation(String text) {
        return AiExplanation.builder()
                .productId(1L)
                .analysisHash("same-hash")
                .explanationText(text)
                .build();
    }
}
