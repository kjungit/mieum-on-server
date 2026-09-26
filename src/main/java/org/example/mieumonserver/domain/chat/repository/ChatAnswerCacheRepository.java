package org.example.mieumonserver.domain.chat.repository;

import java.util.Optional;
import org.example.mieumonserver.domain.chat.entity.ChatAnswerCache;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatAnswerCacheRepository extends JpaRepository<ChatAnswerCache, Long> {

    Optional<ChatAnswerCache> findByQuestionHash(String questionHash);
}
