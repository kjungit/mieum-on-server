package org.example.mieumonserver.domain.child.repository;

import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.domain.child.entity.Child;
import org.example.mieumonserver.domain.child.entity.ChildCautionIngredient;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChildCautionIngredientRepository extends JpaRepository<ChildCautionIngredient, Long> {

    List<ChildCautionIngredient> findAllByChild(Child child);

    boolean existsByChildAndIngredientId(Child child, Long ingredientId);

    Optional<ChildCautionIngredient> findByChildAndIngredientId(Child child, Long ingredientId);

    void deleteAllByChild(Child child);

    void deleteAllByChildIn(List<Child> children);
}
