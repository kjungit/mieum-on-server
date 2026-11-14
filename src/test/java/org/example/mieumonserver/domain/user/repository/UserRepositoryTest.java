package org.example.mieumonserver.domain.user.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.example.mieumonserver.domain.user.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

@DataJpaTest
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    @Test
    void 이메일로_회원을_조회할_수_있다() {
        userRepository.save(User.builder()
                .email("user@mieumon.com")
                .password("encoded-password")
                .nickname("닉네임")
                .build());

        assertThat(userRepository.findByEmail("user@mieumon.com")).isPresent();
        assertThat(userRepository.existsByEmail("user@mieumon.com")).isTrue();
        assertThat(userRepository.existsByEmail("unknown@mieumon.com")).isFalse();
    }

    @Test
    void 이메일은_중복될_수_없다() {
        userRepository.save(User.builder()
                .email("dup@mieumon.com")
                .password("encoded-password")
                .nickname("닉네임1")
                .build());
        userRepository.flush();

        assertThatThrownBy(() -> {
                    userRepository.save(User.builder()
                            .email("dup@mieumon.com")
                            .password("encoded-password")
                            .nickname("닉네임2")
                            .build());
                    userRepository.flush();
                })
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
