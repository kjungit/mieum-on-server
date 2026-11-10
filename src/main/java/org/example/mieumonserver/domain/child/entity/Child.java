package org.example.mieumonserver.domain.child.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.example.mieumonserver.global.common.BaseEntity;

/**
 * 분석 기준이 되는 사람의 프로필 — 본인, 아이, 그 밖의 가족({@link ProfileRelation}). 처음엔 아이 전용이라
 * 클래스·테이블 이름이 {@code Child}/{@code children}으로 남아 있다(출시 전 이름 변경은 세 저장소를 모두
 * 건드리는 데 비해 얻는 게 없어 미뤘다 — domain/child/CLAUDE.md).
 *
 * <p>성별(gender)은 선택 입력이며 분석 로직에서는 아직 쓰이지 않는다 — 기획서 v1 §11.1 이슈#8.
 * 월령은 저장하지 않고 birthDate 기준으로 매 요청 시 계산한다 — 기능정의서 v2 4.1.
 */
@Entity
@Table(name = "children")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Child extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "birth_date", nullable = false)
    private LocalDate birthDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "gender", length = 10)
    private Gender gender;

    // "relation"은 SQL 예약어와 겹칠 수 있어 컬럼명은 relation_type이다.
    @Enumerated(EnumType.STRING)
    @Column(name = "relation_type", nullable = false, length = 10)
    private ProfileRelation relation;

    /** {@code relation}을 주지 않으면 CHILD다 — 기존 호출부(아이 등록)가 그대로 동작하게 한다. */
    @Builder
    private Child(Long userId, String name, LocalDate birthDate, Gender gender, ProfileRelation relation) {
        this.userId = userId;
        this.name = name;
        this.birthDate = birthDate;
        this.gender = gender;
        this.relation = relation == null ? ProfileRelation.CHILD : relation;
    }

    public boolean isSelf() {
        return relation == ProfileRelation.SELF;
    }

    public void updateProfile(String name, LocalDate birthDate, Gender gender) {
        this.name = name;
        this.birthDate = birthDate;
        this.gender = gender;
    }
}
