package org.example.mieumonserver.domain.ocr.repository;

/**
 * 스캔별 항목 수 집계 프로젝션 ({@code ProductCategoryCount}와 같은 방식). getter 이름과 쿼리 별칭이
 * 같아야 매핑된다.
 */
public interface ScanItemCount {

    Long getScanId();

    long getTotalCount();

    long getMatchedCount();
}
