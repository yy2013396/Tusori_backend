package com.yujeong.tusori.user;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "users", uniqueConstraints = {
        @UniqueConstraint(name = "uk_users_kakao_id", columnNames = "kakao_id")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User {

    private static final long INITIAL_ASSETS = 10_000_000L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "kakao_id", nullable = false)
    private Long kakaoId;

    @Column
    private String email;

    @Column(nullable = false)
    private String nickname;

    @Column(nullable = false)
    private long assets;

    public User(Long kakaoId, String email, String nickname) {
        this.kakaoId = kakaoId;
        this.email = email;
        this.nickname = nickname;
        this.assets = INITIAL_ASSETS;
    }

    public void debit(long amount) {
        if (amount <= 0 || assets < amount) {
            throw new IllegalArgumentException("투자금이 부족합니다.");
        }
        assets -= amount;
    }

    public void credit(long amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("거래 금액을 확인해주세요.");
        }
        assets = Math.addExact(assets, amount);
    }

    public void resetAssets() {
        assets = INITIAL_ASSETS;
    }
}
