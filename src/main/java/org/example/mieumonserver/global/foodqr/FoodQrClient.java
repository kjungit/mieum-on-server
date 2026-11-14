package org.example.mieumonserver.global.foodqr;

import java.util.List;
import java.util.Optional;

/**
 * 식약처 푸드QR 실시간식품정보확인서비스 연동 추상화. 벤더/소스가 바뀌면(예: data.go.kr로
 * 이전) 이 인터페이스의 구현체만 바꾸면 된다. 아직 설정되지 않은 경우
 * {@link NotConfiguredFoodQrClient}가 대신 등록된다.
 */
public interface FoodQrClient {

    /**
     * 바코드로 제품 정보(기본정보+원재료+영양표시+알레르기)를 조회한다. 제품이 없으면 빈 값을
     * 반환하고, 외부 API 호출 자체가 실패하면
     * {@link org.example.mieumonserver.global.exception.BusinessException}을 던진다.
     */
    Optional<FoodQrProduct> findByBarcode(String barcode);

    /**
     * 등록된 제품 목록 전체를 기본정보만으로 받는다. 제품명 검색용 카탈로그 동기화에 쓴다 — 푸드QR은
     * 제품명이 정확히 같을 때만 찾아줘서 부분 검색을 하려면 목록을 자체 DB에 넣어둬야 한다
     * (기획서 v1 §11.1 이슈#14).
     */
    List<FoodQrCatalogItem> listCatalog();
}
