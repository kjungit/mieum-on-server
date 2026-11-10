package org.example.mieumonserver.domain.child.repository;

import java.util.List;
import org.example.mieumonserver.domain.child.entity.Child;
import org.example.mieumonserver.domain.child.entity.ProfileRelation;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChildRepository extends JpaRepository<Child, Long> {

    List<Child> findAllByUserId(Long userId);

    boolean existsByUserIdAndRelation(Long userId, ProfileRelation relation);
}
