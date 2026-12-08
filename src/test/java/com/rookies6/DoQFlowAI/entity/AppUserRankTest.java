// === [FEAT rank3] owner:P3 | START ===
package com.rookies6.DoQFlowAI.entity;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** 직급 3단계 판정 (PUSHME.md 2차 확장 1단계) — 사원(1) < 팀장(2) < 관리자(3) */
class AppUserRankTest {

	private static AppUser user(int rankLevel) {
		return AppUser.builder().email("u@example.com").passwordHash("FAKE-LAB-HASH").name("이름")
				.rankLevel(rankLevel).build();
	}

	@Test
	void adminIsOnlyRankThree() {
		assertThat(user(1).isAdmin()).isFalse();
		assertThat(user(2).isAdmin()).isFalse();
		assertThat(user(3).isAdmin()).isTrue();
	}

	@Test
	void leaderOrAboveIncludesAdmin() {
		assertThat(user(1).isLeaderOrAbove()).isFalse();
		assertThat(user(2).isLeaderOrAbove()).isTrue();
		assertThat(user(3).isLeaderOrAbove()).isTrue();
	}

	@Test
	void rankLevelEnumHasThreeLevels() {
		assertThat(RankLevel.of(3)).isEqualTo(RankLevel.ADMIN);
		assertThat(RankLevel.ADMIN.level()).isEqualTo(3);
	}
}
// === [FEAT rank3] END ===
