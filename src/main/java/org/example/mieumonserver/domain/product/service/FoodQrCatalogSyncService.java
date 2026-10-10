package org.example.mieumonserver.domain.product.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.example.mieumonserver.domain.ingredient.service.IngredientService;
import org.example.mieumonserver.domain.product.entity.Product;
import org.example.mieumonserver.domain.product.entity.ProductSource;
import org.example.mieumonserver.domain.product.repository.ProductRepository;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.foodqr.FoodQrCatalogItem;
import org.example.mieumonserver.global.foodqr.FoodQrClient;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 푸드QR 제품 목록을 자체 DB와 맞춘다(기획서 v1 §11.1 이슈#14). 푸드QR은 제품명이 정확히 같을 때만 찾아줘서,
 * 제품명 일부로 검색되게 하려면 목록을 미리 자체 DB에 넣어둬야 한다.
 *
 * <p>목록 전체를 받는 데 25번쯤(100건씩) 호출하면 되므로 매일 전체를 받아 비교한다. 상세(원재료·영양·알레르기,
 * 제품당 4번 호출)는 자체 DB에 없거나 푸드QR 최종 수정일이 더 새로운 제품만 받는다. 날짜 필터로 변경분만 받는
 * 방식과 달리 서버가 며칠 꺼져 있어도 놓치는 변경이 없다. 한 번에 받는 상세 수는 {@code maxProducts}로 막아,
 * 첫 적재(전체 2,500건 안팎)는 여러 날에 나눠 끝난다.
 *
 * <p>직접 등록한 제품({@code SELF})은 바코드가 같아도 덮어쓰지 않는다. 목록에서 사라진 제품도 지우지 않는다 —
 * 즐겨찾기·섭취기록 등이 그 제품을 가리키고 있을 수 있다.
 */
@Slf4j
@Service
public class FoodQrCatalogSyncService {

    // 연달아 이만큼 실패하면 푸드QR 쪽 장애로 보고 이번 실행을 멈춘다 — 남은 제품은 다음 실행에서 다시 대상이 된다.
    private static final int MAX_CONSECUTIVE_FAILURES = 5;

    private final FoodQrClient foodQrClient;
    private final FoodQrImportService foodQrImportService;
    private final ProductRepository productRepository;
    private final IngredientService ingredientService;

    public FoodQrCatalogSyncService(
            FoodQrClient foodQrClient,
            FoodQrImportService foodQrImportService,
            ProductRepository productRepository,
            IngredientService ingredientService) {
        this.foodQrClient = foodQrClient;
        this.foodQrImportService = foodQrImportService;
        this.productRepository = productRepository;
        this.ingredientService = ingredientService;
    }

    /**
     * 외부 호출이 수천 번 이어질 수 있어 트랜잭션 없이 돈다. 저장은 제품마다 {@link FoodQrProductWriter}의
     * 트랜잭션으로 따로 커밋되므로 중간에 멈춰도 이미 받은 제품은 남는다.
     *
     * @throws BusinessException 목록 자체를 받지 못한 경우
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public SyncResult sync(int maxProducts) {
        Map<String, LocalDate> modifiedOnByBarcode = latestByBarcode(foodQrClient.listCatalog());
        Map<String, Product> existingByBarcode = productRepository.findAllByBarcodeIn(modifiedOnByBarcode.keySet()).stream()
                .collect(Collectors.toMap(Product::getBarcode, Function.identity()));

        // 이미 있는 제품의 변경을 먼저 받는다 — 첫 적재가 여러 날 걸리는 동안 갱신이 밀리지 않게 한다.
        List<String> refreshTargets = new ArrayList<>();
        List<String> importTargets = new ArrayList<>();
        modifiedOnByBarcode.forEach((barcode, modifiedOn) -> {
            Product existing = existingByBarcode.get(barcode);
            if (existing == null) {
                importTargets.add(barcode);
            } else if (isOutdated(existing, modifiedOn)) {
                refreshTargets.add(barcode);
            }
        });
        List<String> targets = new ArrayList<>(refreshTargets);
        targets.addAll(importTargets);

        Map<String, Long> ingredientIdByText = targets.isEmpty() ? Map.of() : ingredientService.ingredientIdLookup();
        int refreshed = 0;
        int imported = 0;
        int failed = 0;
        int consecutiveFailures = 0;
        int attempted = 0;
        for (String barcode : targets) {
            if (attempted >= maxProducts || consecutiveFailures >= MAX_CONSECUTIVE_FAILURES) {
                break;
            }
            attempted++;
            Product existing = existingByBarcode.get(barcode);
            try {
                if (existing != null) {
                    refreshed += foodQrImportService.refresh(existing, ingredientIdByText) ? 1 : 0;
                } else {
                    imported += foodQrImportService.importNew(barcode, ingredientIdByText) ? 1 : 0;
                }
                consecutiveFailures = 0;
            } catch (BusinessException e) {
                failed++;
                consecutiveFailures++;
                log.warn("푸드QR 상세 조회 실패: barcode={}, message={}", barcode, e.getMessage());
            } catch (DataIntegrityViolationException e) {
                // 그사이 사용자가 같은 바코드를 스캔해 먼저 저장했다. 다음 실행에서는 기존 제품으로 비교된다.
                log.info("푸드QR 동기화 중 같은 바코드가 먼저 저장됨: barcode={}", barcode);
            }
        }
        if (consecutiveFailures >= MAX_CONSECUTIVE_FAILURES) {
            log.warn("푸드QR 상세 조회가 연달아 {}번 실패해 이번 동기화를 멈춥니다.", consecutiveFailures);
        }
        return new SyncResult(
                modifiedOnByBarcode.size(), refreshTargets.size(), importTargets.size(), refreshed, imported, failed,
                targets.size() - attempted);
    }

    /** 같은 제품이 버전별로 여러 행 들어 있다(전체 2,486행 중 바코드 기준 2,368개, 2026-10 실측) — 가장 최근 것만 쓴다. */
    private Map<String, LocalDate> latestByBarcode(List<FoodQrCatalogItem> catalog) {
        Map<String, LocalDate> latest = new HashMap<>();
        for (FoodQrCatalogItem item : catalog) {
            String barcode = Product.normalizeBarcode(item.barcode());
            if (barcode == null) {
                continue;
            }
            latest.merge(barcode, nullToMin(item.lastModifiedOn()), (a, b) -> a.isAfter(b) ? a : b);
        }
        return latest;
    }

    private boolean isOutdated(Product existing, LocalDate catalogModifiedOn) {
        if (existing.getSource() != ProductSource.MFDS_API) {
            return false;
        }
        if (existing.getExternalModifiedOn() == null) {
            return true;
        }
        return catalogModifiedOn.isAfter(existing.getExternalModifiedOn());
    }

    // 수정일을 모르는 행은 "가장 오래됨"으로 본다 — 매일 다시 받지 않게 한다.
    private LocalDate nullToMin(LocalDate date) {
        return date == null ? LocalDate.MIN : date;
    }

    /**
     * @param catalogSize 푸드QR 목록의 제품 수(바코드 기준)
     * @param outdated 자체 DB에 있지만 푸드QR 쪽이 더 새로운 제품 수
     * @param missing 자체 DB에 없는 제품 수
     * @param remaining 상한이나 연속 실패 때문에 이번에 시도하지 못한 제품 수 — 다음 실행에서 이어 받는다
     */
    public record SyncResult(
            int catalogSize, int outdated, int missing, int refreshed, int imported, int failed, int remaining) {}
}
