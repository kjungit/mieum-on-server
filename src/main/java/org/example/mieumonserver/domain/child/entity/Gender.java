package org.example.mieumonserver.domain.child.entity;

/**
 * 선택 입력 — 분석 로직에서는 아직 쓰이지 않는다. 안전 관련 판정에 쓰이는 값이 아니므로
 * 알레르기 상태(HAS/NONE/UNKNOWN)와 달리 3단계로 만들 필요가 없다: 미선택은 null로 표현한다.
 */
public enum Gender {
    MALE,
    FEMALE
}
