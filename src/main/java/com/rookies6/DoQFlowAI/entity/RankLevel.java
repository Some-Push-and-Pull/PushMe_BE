package com.rookies6.DoQFlowAI.entity;

/**
 * 직급 3단계 — 사원(1) < 팀장(2) < 관리자(3)
 *
 * <p>app_user.rank_level은 INT이고 CHECK (rank_level BETWEEN 1 AND 3)가 걸려 있다 (V13).
 * 관리자(3)는 팀장 기능을 전부 쓴다. 판정은 AppUser.isAdmin(), AppUser.isLeaderOrAbove()로 한다.
 * AppUser는 이 값을 int로 들고 있으므로 이 enum은 JPA 매핑이 아니라
 * 판정부에서 숫자 대신 이름을 쓰기 위한 것이다.
 *
 * <p>DB의 role 칸(V4)은 남아 있지만 코드는 쓰지 않는다. 권한 분기는 직급과
 * "그 콘텐츠의 작성자(등록자)인지" 두 가지로만 결정한다.
 */
public enum RankLevel {

	STAFF(1),
	LEAD(2),
	// === [FEAT rank3] owner:P3 | START ===
	ADMIN(3);
	// === [FEAT rank3] END ===

	private final int level;

	RankLevel(int level) {
		this.level = level;
	}

	public int level() {
		return level;
	}

	public static RankLevel of(int level) {
		for (RankLevel r : values()) {
			if (r.level == level) {
				return r;
			}
		}
		throw new IllegalArgumentException("unknown rankLevel: " + level);
	}
}
