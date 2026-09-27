package org.example.mieumonserver.domain.activity.repository;

import java.util.List;
import org.example.mieumonserver.domain.activity.entity.IntakeRecord;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 섭취 기록 조회/등록 API는 아직 없다(P2, 기능정의서 v2 14장). 이 Repository는 아이 삭제와
 * 개인정보 파기 배치가 기록을 지우기 위해 먼저 필요해서 만들어졌다 — 기록을 남긴 채 아이 정보만
 * 지우면 FK 때문에 삭제가 실패한다.
 */
public interface IntakeRecordRepository extends JpaRepository<IntakeRecord, Long> {

    void deleteAllByChildIdIn(List<Long> childIds);

    void deleteAllByChildId(Long childId);
}
