package org.example.mieumonserver.domain.child.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.example.mieumonserver.domain.child.entity.Child;
import org.example.mieumonserver.domain.child.entity.Gender;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

@DataJpaTest
class ChildRepositoryTest {

    @Autowired
    private ChildRepository childRepository;

    @Test
    void 사용자_ID로_아이_목록을_조회할_수_있다() {
        childRepository.save(Child.builder()
                .userId(1L)
                .name("첫째")
                .birthDate(LocalDate.now().minusMonths(11))
                .gender(Gender.FEMALE)
                .build());
        childRepository.save(Child.builder()
                .userId(1L)
                .name("둘째")
                .birthDate(LocalDate.now().minusMonths(3))
                .gender(null)
                .build());
        childRepository.save(
                Child.builder().userId(2L).name("다른유저아이").birthDate(LocalDate.now()).build());

        assertThat(childRepository.findAllByUserId(1L)).hasSize(2);
        assertThat(childRepository.findAllByUserId(2L)).hasSize(1);
        assertThat(childRepository.findAllByUserId(999L)).isEmpty();
    }
}
