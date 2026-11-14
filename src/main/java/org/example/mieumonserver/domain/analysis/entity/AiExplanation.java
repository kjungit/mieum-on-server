package org.example.mieumonserver.domain.analysis.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
 * AI 설명 캐시. analysisHash = productId + 구조화된 분석결과(ageWarning/allergyWarning/
 * highSodium/sugarIncluded 등) 조합의 해시 — 기획서 v1 §11.1 이슈#9. 같은 제품이라도 아이의
 * 알레르기/연령 조건에 따라 분석결과 조합이 다르면 별도 캐시 항목이 된다. AI를 호출하기 전에
 * 항상 이 캐시를 먼저 조회한다.
 */
@Entity
@Table(name = "ai_explanations")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AiExplanation extends BaseCreatedAtEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "analysis_hash", nullable = false, unique = true)
    private String analysisHash;

    @Column(name = "explanation_text", nullable = false, columnDefinition = "text")
    private String explanationText;

    @Builder
    private AiExplanation(Long productId, String analysisHash, String explanationText) {
        this.productId = productId;
        this.analysisHash = analysisHash;
        this.explanationText = explanationText;
    }
}
