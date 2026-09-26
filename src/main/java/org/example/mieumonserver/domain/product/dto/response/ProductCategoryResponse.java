package org.example.mieumonserver.domain.product.dto.response;

/**
 * 카테고리 하나와 그 안의 제품 수. 개수를 함께 주는 이유는 목록 화면이 "비어 있는 카테고리"를
 * 보여주지 않도록 프론트가 판단할 수 있게 하기 위해서다.
 */
public record ProductCategoryResponse(String category, long productCount) {}
