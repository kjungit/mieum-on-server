package org.example.mieumonserver.domain.ingredient.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 분석 규칙의 근거 자료. "근거 보기" 기능의 데이터 소스이며, AI가 임의로 근거를 만들지 않는다
 * — 기획서 v1 3장.
 */
@Entity
@Table(name = "analysis_evidences")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AnalysisEvidence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ingredient_rule_id", nullable = false)
    private IngredientRule ingredientRule;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "source_org", nullable = false)
    private String sourceOrg;

    @Column(name = "source_url")
    private String sourceUrl;

    @Column(name = "description", columnDefinition = "text")
    private String description;

    @Builder
    private AnalysisEvidence(
            IngredientRule ingredientRule, String title, String sourceOrg, String sourceUrl, String description) {
        this.ingredientRule = ingredientRule;
        this.title = title;
        this.sourceOrg = sourceOrg;
        this.sourceUrl = sourceUrl;
        this.description = description;
    }
}
