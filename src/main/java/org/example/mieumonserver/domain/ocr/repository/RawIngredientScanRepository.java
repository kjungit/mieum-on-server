package org.example.mieumonserver.domain.ocr.repository;

import java.util.List;
import org.example.mieumonserver.domain.ocr.entity.RawIngredientScan;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RawIngredientScanRepository extends JpaRepository<RawIngredientScan, Long> {

    List<RawIngredientScan> findAllByUserId(Long userId);

    void deleteAllByUserId(Long userId);
}
