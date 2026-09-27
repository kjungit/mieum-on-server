package org.example.mieumonserver.domain.chat.repository;

import java.util.Optional;
import org.example.mieumonserver.domain.chat.entity.ChatAnswerCache;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatAnswerCacheRepository extends JpaRepository<ChatAnswerCache, Long> {

    Optional<ChatAnswerCache> findByQuestionHash(String questionHash);

    /**
     * 개인화된 답변은 아이의 알레르기/월령을 담고 있어 개인정보다. FK가 없어 아이/회원을 지워도
     * DB가 막아주지 않으므로, 삭제하는 쪽에서 반드시 함께 지운다.
     */
    void deleteAllByChildId(Long childId);

    void deleteAllByUserId(Long userId);
}
