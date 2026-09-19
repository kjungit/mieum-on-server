package org.example.mieumonserver.domain.ingredient.entity;

/**
 * 임계치의 분모. 제품 영양정보({@code nutritions.basis})가 PER_100G일 수도 PER_SERVING일 수도
 * 있어서, 분모가 다른 값을 그대로 비교하면 틀린 판정이 나온다 — 평가 시 분모가 맞는 임계치만 쓴다.
 *
 * <p>PER_100KCAL은 영양성분/열량 비율이라 제품이 어느 basis로 표기돼 있든 계산할 수 있다.
 */
public enum ThresholdBasis {
    PER_100KCAL,
    PER_100G,
    PER_SERVING
}
