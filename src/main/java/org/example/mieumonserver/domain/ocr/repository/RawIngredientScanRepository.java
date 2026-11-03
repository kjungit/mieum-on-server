package org.example.mieumonserver.domain.ocr.repository;

import java.util.List;
import org.example.mieumonserver.domain.ocr.entity.RawIngredientScan;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RawIngredientScanRepository extends JpaRepository<RawIngredientScan, Long> {

    List<RawIngredientScan> findAllByUserId(Long userId);

    Slice<RawIngredientScan> findByUserId(Long userId, Pageable pageable);

    void deleteAllByUserId(Long userId);

    List<RawIngredientScan> findAllByChildId(Long childId);

    void deleteAllByChildId(Long childId);
}
