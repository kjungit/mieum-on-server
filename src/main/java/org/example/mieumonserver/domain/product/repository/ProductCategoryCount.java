package org.example.mieumonserver.domain.product.repository;

/**
 * 카테고리 목록 조회용 프로젝션. 쿼리에서 DTO를 직접 만들지 않고 인터페이스로 받아 Service가
 * 응답 DTO로 옮긴다 — Repository가 dto 패키지를 알게 하지 않으려는 것이다.
 *
 * <p>getter 이름과 쿼리의 별칭이 같아야 매핑된다.
 */
public interface ProductCategoryCount {

    String getCategory();

    long getProductCount();
}
