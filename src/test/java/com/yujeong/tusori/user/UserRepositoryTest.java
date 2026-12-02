package com.yujeong.tusori.user;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    @Test
    void 카카오회원번호로회원을조회한다() {
        User saved = userRepository.saveAndFlush(new User(12345L, null, "투설이"));

        User found = userRepository.findByKakaoId(12345L).orElseThrow();

        assertThat(found.getId()).isEqualTo(saved.getId());
        assertThat(found.getAssets()).isEqualTo(10_000_000L);
        assertThat(found.getNickname()).isEqualTo("투설이");
    }
}
