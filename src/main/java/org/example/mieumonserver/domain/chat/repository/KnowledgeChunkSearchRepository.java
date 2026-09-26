package org.example.mieumonserver.domain.chat.repository;

import java.util.List;
import org.example.mieumonserver.domain.chat.entity.KnowledgeSourceType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * knowledge_chunks.embedding(vector 타입)만 다루는 전용 리포지토리. Hibernate/JPA가 pgvector의
 * vector 타입을 모르기 때문에 {@link KnowledgeChunk}에는 이 컬럼을 매핑하지 않고, 여기서
 * JdbcTemplate 네이티브 쿼리로만 읽고 쓴다.
 *
 * <p>H2로 띄우는 단위/통합 테스트에는 pgvector 확장이 없어 이 클래스는 자동 테스트 대상에서
 * 제외한다 — 로컬 Postgres에 대한 수동 검증으로 대신한다 (설계안 "알려진 제약" 참고). 벡터 근접
 * 검색 인덱스(ivfflat/hnsw)는 코퍼스가 작은 동안은 만들지 않고 순차 스캔으로 충분하다고 보고
 * 의도적으로 생략했다.
 */
@Repository
public class KnowledgeChunkSearchRepository {

    private final JdbcTemplate jdbcTemplate;

    public KnowledgeChunkSearchRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void updateEmbedding(Long chunkId, float[] embedding) {
        jdbcTemplate.update(
                "UPDATE knowledge_chunks SET embedding = ?::vector WHERE id = ?", toVectorLiteral(embedding), chunkId);
    }

    public List<SearchResult> search(float[] queryEmbedding, int topK) {
        return jdbcTemplate.query(
                "SELECT id, source_type, source_id, title, content, source_org, source_url "
                        + "FROM knowledge_chunks WHERE embedding IS NOT NULL "
                        + "ORDER BY embedding <=> ?::vector LIMIT ?",
                (rs, rowNum) -> new SearchResult(
                        rs.getLong("id"),
                        KnowledgeSourceType.valueOf(rs.getString("source_type")),
                        rs.getLong("source_id"),
                        rs.getString("title"),
                        rs.getString("content"),
                        rs.getString("source_org"),
                        rs.getString("source_url")),
                toVectorLiteral(queryEmbedding),
                topK);
    }

    private String toVectorLiteral(float[] vector) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(vector[i]);
        }
        return sb.append(']').toString();
    }

    public record SearchResult(
            Long id, KnowledgeSourceType sourceType, Long sourceId, String title, String content, String sourceOrg, String sourceUrl) {}
}
