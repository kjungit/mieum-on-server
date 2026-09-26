-- RAG 챗봇(domain/chat) 지원. embedding 컬럼은 JPA 매핑 대상이 아니다 —
-- KnowledgeChunkSearchRepository가 JdbcTemplate으로 직접 다룬다 (Hibernate가 vector 타입을 모름).
CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE knowledge_chunks (
    id BIGSERIAL PRIMARY KEY,
    source_type VARCHAR(30) NOT NULL,
    source_id BIGINT NOT NULL,
    title VARCHAR(255),
    source_org VARCHAR(255),
    source_url VARCHAR(255),
    content TEXT NOT NULL,
    embedding vector(768),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);
CREATE INDEX idx_knowledge_chunks_source ON knowledge_chunks(source_type, source_id);

CREATE TABLE chat_answer_cache (
    id BIGSERIAL PRIMARY KEY,
    question_hash VARCHAR(64) NOT NULL UNIQUE,
    intent VARCHAR(20) NOT NULL,
    user_id BIGINT NOT NULL,
    child_id BIGINT,
    product_id BIGINT,
    answer_text TEXT NOT NULL,
    cited_chunk_ids TEXT,
    created_at TIMESTAMP NOT NULL
);
