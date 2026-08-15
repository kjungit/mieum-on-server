package org.example.mieumonserver.domain.analysis.repository;

import java.util.Optional;
import org.example.mieumonserver.domain.analysis.entity.AiExplanation;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AiExplanationRepository extends JpaRepository<AiExplanation, Long> {

    Optional<AiExplanation> findByAnalysisHash(String analysisHash);
}
