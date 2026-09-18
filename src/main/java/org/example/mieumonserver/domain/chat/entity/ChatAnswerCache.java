package org.example.mieumonserver.domain.chat.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.example.mieumonserver.global.common.BaseCreatedAtEntity;

/**
 * 챗봇 답변 캐시. questionHash = intent + 정규화된 질문 (+ personalized면 AnalysisHasher 결과
 * 해시)의 SHA-256 — {@code AiExplanation.analysisHash}와 동일한 설계. 같은 질문이라도 아이의
 * 알레르기/제품 조건에 따라 분석 결과가 다르면 별도 캐시 항목이 된다.
 */
@Entity
@Table(name = "chat_answer_cache")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChatAnswerCache extends BaseCreatedAtEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "question_hash", nullable = false, unique = true)
    private String questionHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "intent", nullable = false, length = 20)
    private ChatIntent intent;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "child_id")
    private Long childId;

    @Column(name = "product_id")
    private Long productId;

    @Column(name = "answer_text", nullable = false, columnDefinition = "text")
    private String answerText;

    @Column(name = "cited_chunk_ids", columnDefinition = "text")
    private String citedChunkIds;

    @Builder
    private ChatAnswerCache(
            String questionHash,
            ChatIntent intent,
            Long userId,
            Long childId,
            Long productId,
            String answerText,
            String citedChunkIds) {
        this.questionHash = questionHash;
        this.intent = intent;
        this.userId = userId;
        this.childId = childId;
        this.productId = productId;
        this.answerText = answerText;
        this.citedChunkIds = citedChunkIds;
    }
}
