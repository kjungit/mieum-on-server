package org.example.mieumonserver.domain.chat.repository;

import org.example.mieumonserver.domain.chat.entity.KnowledgeChunk;
import org.springframework.data.jpa.repository.JpaRepository;

public interface KnowledgeChunkRepository extends JpaRepository<KnowledgeChunk, Long> {}
