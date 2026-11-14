package org.example.mieumonserver.domain.analysis.dto.response;

/**
 * 보호자가 아이에게 직접 지정한 주의 성분(CHILD_CAUTION_INGREDIENTS)이 제품/스캔에 들어 있는 경우.
 * 규칙(INGREDIENT_RULES) 기반 {@link CautionFindingResponse}와 달리 근거 문서가 없는 보호자 판단이라
 * 심각도·근거 필드를 두지 않는다.
 */
public record ParentCautionFindingResponse(Long ingredientId, String ingredientName) {}
