package org.example.mieumonserver.domain.child.entity;

/**
 * 체크박스(있음/없음) 2단계가 아니라 3단계로 관리한다 — "체크 안 함"이 "없음"으로 오인되지 않게 하기 위함.
 * 기능정의서 v2 4.2.
 */
public enum AllergyStatus {
    HAS,
    NONE,
    UNKNOWN
}
