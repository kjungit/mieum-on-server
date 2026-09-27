package org.example.mieumonserver.domain.ocr.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.example.mieumonserver.domain.ocr.entity.RawIngredientScan;
import org.example.mieumonserver.domain.ocr.entity.RawIngredientScanItem;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

@DataJpaTest
class RawIngredientScanItemRepositoryTest {

    @Autowired
    private RawIngredientScanRepository rawIngredientScanRepository;

    @Autowired
    private RawIngredientScanItemRepository rawIngredientScanItemRepository;

    @Test
    void 스캔별로_전체_개수와_매칭_개수를_한_번에_센다() {
        RawIngredientScan mixed = saveScan();
        saveItem(mixed, "우유", 1L, 0);
        saveItem(mixed, "대두", 2L, 1);
        saveItem(mixed, "XX농축액", null, 2);
        RawIngredientScan allUnmatched = saveScan();
        saveItem(allUnmatched, "YY추출물", null, 0);
        RawIngredientScan empty = saveScan();

        Map<Long, ScanItemCount> counts = rawIngredientScanItemRepository
                .countByScans(List.of(mixed, allUnmatched, empty))
                .stream()
                .collect(Collectors.toMap(ScanItemCount::getScanId, Function.identity()));

        assertThat(counts.get(mixed.getId()).getTotalCount()).isEqualTo(3);
        assertThat(counts.get(mixed.getId()).getMatchedCount()).isEqualTo(2);
        // 매칭이 하나도 없으면 SUM이 NULL이 아니라 0이어야 한다.
        assertThat(counts.get(allUnmatched.getId()).getTotalCount()).isEqualTo(1);
        assertThat(counts.get(allUnmatched.getId()).getMatchedCount()).isZero();
        assertThat(counts).doesNotContainKey(empty.getId());
    }

    @Test
    void 스캔_항목은_라벨_순서대로_조회된다() {
        RawIngredientScan scan = saveScan();
        saveItem(scan, "세번째", null, 2);
        saveItem(scan, "첫번째", null, 0);
        saveItem(scan, "두번째", null, 1);

        List<RawIngredientScanItem> items =
                rawIngredientScanItemRepository.findAllByRawIngredientScanOrderByDisplayOrderAsc(scan);

        assertThat(items).extracting(RawIngredientScanItem::getRawText).containsExactly("첫번째", "두번째", "세번째");
    }

    private RawIngredientScan saveScan() {
        return rawIngredientScanRepository.save(RawIngredientScan.builder()
                .userId(1L)
                .imageUrl("/uploads/scan.jpg")
                .ocrRawText("원문")
                .build());
    }

    private void saveItem(RawIngredientScan scan, String rawText, Long ingredientId, int order) {
        rawIngredientScanItemRepository.save(RawIngredientScanItem.builder()
                .rawIngredientScan(scan)
                .rawText(rawText)
                .ingredientId(ingredientId)
                .displayOrder(order)
                .build());
    }
}
