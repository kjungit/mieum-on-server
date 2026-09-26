package org.example.mieumonserver.domain.ocr.repository;

import java.util.List;
import org.example.mieumonserver.domain.ocr.entity.RawIngredientScan;
import org.example.mieumonserver.domain.ocr.entity.RawIngredientScanItem;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RawIngredientScanItemRepository extends JpaRepository<RawIngredientScanItem, Long> {

    List<RawIngredientScanItem> findAllByRawIngredientScan(RawIngredientScan rawIngredientScan);

    void deleteAllByRawIngredientScanIn(List<RawIngredientScan> scans);
}
