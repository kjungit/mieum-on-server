package org.example.mieumonserver.domain.child.entity;

/**
 * 프로필이 계정 주인과 어떤 관계인지. 서비스가 영유아 부모만이 아니라 본인·가족이 먹는 것을 확인하려는
 * 모든 사용자를 대상으로 넓어지면서 생겼다(기획서 v1 §1 초기 타깃 변경).
 *
 * <p>분석 규칙은 이 값이 아니라 생년월일(월령)로 갈린다 — SELF라서 성인 기준이 적용되는 게 아니라 나이가
 * 성인이라서다. 이 값은 화면 표시("나"/"아이"/"가족")와 "본인 프로필은 하나"라는 제약에만 쓴다.
 * SELF는 회원당 하나다(V18 부분 유니크 인덱스 + {@code ChildService.register} 검증).
 */
public enum ProfileRelation {
    SELF,
    CHILD,
    FAMILY
}
