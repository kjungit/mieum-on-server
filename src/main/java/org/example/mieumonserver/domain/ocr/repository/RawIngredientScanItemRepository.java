package org.example.mieumonserver.domain.ocr.repository;

import java.util.List;
import org.example.mieumonserver.domain.ocr.entity.RawIngredientScan;
import org.example.mieumonserver.domain.ocr.entity.RawIngredientScanItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RawIngredientScanItemRepository extends JpaRepository<RawIngredientScanItem, Long> {

    /** 라벨에 적힌 순서(display_order)대로 돌려준다 — 정렬 없이 조회하면 DB가 순서를 보장하지 않는다. */
    List<RawIngredientScanItem> findAllByRawIngredientScanOrderByDisplayOrderAsc(RawIngredientScan rawIngredientScan);

    void deleteAllByRawIngredientScanIn(List<RawIngredientScan> scans);

    /** 스캔 목록 화면용 — 스캔마다 항목을 따로 조회하면 N+1이 되므로 한 번에 집계한다. */
    @Query("SELECT i.rawIngredientScan.id AS scanId, COUNT(i) AS totalCount, "
            + "SUM(CASE WHEN i.matchStatus = org.example.mieumonserver.domain.ocr.entity.MatchStatus.MATCHED "
            + "THEN 1 ELSE 0 END) AS matchedCount "
            + "FROM RawIngredientScanItem i WHERE i.rawIngredientScan IN :scans "
            + "GROUP BY i.rawIngredientScan.id")
    List<ScanItemCount> countByScans(@Param("scans") List<RawIngredientScan> scans);
}
