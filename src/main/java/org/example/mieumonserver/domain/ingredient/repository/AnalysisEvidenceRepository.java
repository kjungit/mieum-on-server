package org.example.mieumonserver.domain.ingredient.repository;

import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.domain.ingredient.entity.AnalysisEvidence;
import org.example.mieumonserver.domain.ingredient.entity.IngredientRule;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AnalysisEvidenceRepository extends JpaRepository<AnalysisEvidence, Long> {

    List<AnalysisEvidence> findAllByIngredientRule(IngredientRule ingredientRule);

    void deleteAllByIngredientRule(IngredientRule ingredientRule);

    Optional<AnalysisEvidence> findByIdAndIngredientRule(Long id, IngredientRule ingredientRule);

    List<AnalysisEvidence> findAllByIngredientRule_IdIn(List<Long> ingredientRuleIds);
}
