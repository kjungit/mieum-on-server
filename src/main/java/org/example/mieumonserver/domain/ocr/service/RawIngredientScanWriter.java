package org.example.mieumonserver.domain.ocr.service;

import java.util.List;
import org.example.mieumonserver.domain.ocr.entity.RawIngredientScan;
import org.example.mieumonserver.domain.ocr.entity.RawIngredientScanItem;
import org.example.mieumonserver.domain.ocr.repository.RawIngredientScanItemRepository;
import org.example.mieumonserver.domain.ocr.repository.RawIngredientScanRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 스캔과 그 항목을 한 트랜잭션으로 저장한다. {@link RawIngredientScanService#create}는 업로드·OCR 같은
 * 외부 호출을 트랜잭션 밖에서 하고, DB에 쓰는 이 구간만 트랜잭션으로 묶는다 — 같은 클래스 안의
 * 메서드 호출은 프록시를 거치지 않아 {@code @Transactional}이 걸리지 않으므로 빈을 나눴다.
 */
@Service
public class RawIngredientScanWriter {

    private final RawIngredientScanRepository rawIngredientScanRepository;
    private final RawIngredientScanItemRepository rawIngredientScanItemRepository;

    public RawIngredientScanWriter(
            RawIngredientScanRepository rawIngredientScanRepository,
            RawIngredientScanItemRepository rawIngredientScanItemRepository) {
        this.rawIngredientScanRepository = rawIngredientScanRepository;
        this.rawIngredientScanItemRepository = rawIngredientScanItemRepository;
    }

    @Transactional
    public RawIngredientScan save(RawIngredientScan scan, List<RawIngredientScanItem> items) {
        RawIngredientScan saved = rawIngredientScanRepository.save(scan);
        rawIngredientScanItemRepository.saveAll(items);
        return saved;
    }
}
