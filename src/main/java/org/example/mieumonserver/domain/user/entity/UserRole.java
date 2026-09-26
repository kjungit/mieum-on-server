package org.example.mieumonserver.domain.user.entity;

/**
 * 사용자 역할. ADMIN은 성분·분석규칙·근거·제품 같은 운영 데이터를 쓰기 위한 역할이다
 * (기획서 v1 §11.1 이슈#3 "분석 규칙은 운영자가 값을 수정").
 */
public enum UserRole {
    USER,
    ADMIN
}
