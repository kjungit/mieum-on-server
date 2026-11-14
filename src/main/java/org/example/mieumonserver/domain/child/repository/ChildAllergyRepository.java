package org.example.mieumonserver.domain.child.repository;

import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.domain.child.entity.Child;
import org.example.mieumonserver.domain.child.entity.ChildAllergy;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChildAllergyRepository extends JpaRepository<ChildAllergy, Long> {

    Optional<ChildAllergy> findByChildAndIngredientId(Child child, Long ingredientId);

    List<ChildAllergy> findAllByChild(Child child);

    void deleteAllByChild(Child child);

    void deleteAllByChildIn(List<Child> children);
}
