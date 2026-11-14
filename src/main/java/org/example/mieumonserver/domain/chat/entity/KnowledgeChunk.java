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
import org.example.mieumonserver.global.common.BaseEntity;

/**
 * 색인된 지식 청크. ingredient 도메인의 Ingredient/IngredientRule/AnalysisEvidence를 재색인
 * 시점에 평평하게(denormalize) 복사해 넣는다 — 도메인 간 FK는 걸지 않고 sourceId(Long)만 둔다
 * (domain/CLAUDE.md의 크로스 도메인 FK 규칙과 동일).
 *
 * <p>embedding 컬럼(vector 타입)은 여기 매핑하지 않는다 — Hibernate가 pgvector의 vector 타입을
 * 모르기 때문에 {@code KnowledgeChunkSearchRepository}가 JdbcTemplate으로 직접 읽고 쓴다.
 */
@Entity
@Table(name = "knowledge_chunks")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class KnowledgeChunk extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 30)
    private KnowledgeSourceType sourceType;

    @Column(name = "source_id", nullable = false)
    private Long sourceId;

    @Column(name = "title")
    private String title;

    @Column(name = "source_org")
    private String sourceOrg;

    @Column(name = "source_url")
    private String sourceUrl;

    @Column(name = "content", nullable = false, columnDefinition = "text")
    private String content;

    @Builder
    private KnowledgeChunk(
            KnowledgeSourceType sourceType, Long sourceId, String title, String sourceOrg, String sourceUrl, String content) {
        this.sourceType = sourceType;
        this.sourceId = sourceId;
        this.title = title;
        this.sourceOrg = sourceOrg;
        this.sourceUrl = sourceUrl;
        this.content = content;
    }
}
