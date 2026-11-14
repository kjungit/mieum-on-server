package org.example.mieumonserver.global.common;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * 이미 DB에 저장된 캐시 키·refresh 토큰 해시와 호환돼야 하므로, 알려진 값으로 출력 형식
 * (UTF-8 입력, 소문자 hex)을 고정한다.
 */
class Sha256Test {

    @Test
    void 표준_테스트_벡터와_같은_값을_낸다() {
        assertThat(Sha256.hex("abc"))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    @Test
    void 한글은_UTF_8로_인코딩해_해시한다() {
        assertThat(Sha256.hex("우유"))
                .isEqualTo("2b7e75051be2c51a0337cb5b012dc696bf38c862893320029b90145ba66966ee");
    }
}
