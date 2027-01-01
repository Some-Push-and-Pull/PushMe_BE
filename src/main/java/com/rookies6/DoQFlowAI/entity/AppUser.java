package com.rookies6.DoQFlowAI.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "app_user")
public class AppUser extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, unique = true, updatable = false, length = 36)
	private String publicId;

	@Column(nullable = false, unique = true)
	private String email;

	@Column(nullable = false, length = 60)
	private String passwordHash;

	/** 직전 비밀번호 해시. 바로 이전 비밀번호로 되돌리는 것을 막는 데만 쓴다 (3-1) */
	@Column(length = 60)
	private String previousPasswordHash;

	/** Access Token 버전 (4-2). 엔티티 저장으로 되돌아가지 않게 AppUserRepository.bumpTokenVersion으로만 올린다 */
	@Column(nullable = false, updatable = false)
	private int tokenVersion;

	@Column(nullable = false, length = 50)
	private String name;

	@Column(nullable = false)
	private int rankLevel;

	@Column(nullable = false)
	private int failedLoginCount;

	private LocalDateTime lockedUntil;

	// === [FEAT account] owner:P1 | START ===
	/** 계정 상태 (V4__user_status_role.sql). ACTIVE만 로그인과 토큰 재발급이 된다 */
	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private UserStatus status;
	// [FEAT rank3] role 칸(V4)은 DB에 남지만 매핑하지 않는다. INSERT 시 DB 기본값 'USER'가 들어간다
	// === [FEAT account] END ===

	// === [FEAT password] owner:P1 | START ===
	/**
	 * 임시 비밀번호로 로그인한 계정 (V6__password_reset_request.sql).
	 * 화면이 비밀번호 변경 화면으로 보내는 안내용 표시다. 서버는 이 값으로 요청을 막지 않는다.
	 */
	@Column(nullable = false)
	private boolean mustChangePassword;
	// === [FEAT password] END ===

	/**
	 * 관리자는 rankLevel 3이다. 회원가입은 @Max(2)라 3을 넘길 수 없다.
	 * 관리자 계정은 lab의 LabAdminInitializer만 만든다.
	 */
	@Builder
	private AppUser(String email, String passwordHash, String name, int rankLevel) {
		this.publicId = UUID.randomUUID().toString();
		this.email = email;
		this.passwordHash = passwordHash;
		this.name = name;
		this.rankLevel = rankLevel;
		// === [FEAT account] owner:P1 | START ===
		this.status = UserStatus.ACTIVE;
		// === [FEAT account] END ===
	}

	// === [FEAT account] owner:P1 | START ===
	public boolean isActive() {
		return status == UserStatus.ACTIVE;
	}

	// === [FEAT rank3] owner:P3 | START ===
	/** 관리자(직급 3) 판정. 이 값(DB)으로만 한다. 토큰이나 요청 값을 믿지 않는다 */
	public boolean isAdmin() {
		return rankLevel == RankLevel.ADMIN.level();
	}

	/** 팀장 이상(직급 2, 3) 판정. 관리자는 팀장 기능을 전부 쓴다 */
	public boolean isLeaderOrAbove() {
		return rankLevel >= RankLevel.LEAD.level();
	}
	// === [FEAT rank3] END ===

	/** 본인 탈퇴. 행은 지우지 않는다(하위 데이터 FK가 RESTRICT) */
	public void withdraw() {
		this.status = UserStatus.WITHDRAWN;
	}

	/** 관리자 정지. 정상(ACTIVE) 계정만 정지된다. 탈퇴 계정을 실수로 정지로 바꾸지 않는다 */
	public void suspend() {
		if (this.status == UserStatus.ACTIVE) {
			this.status = UserStatus.SUSPENDED;
		}
	}

	/** 관리자 직급 변경 < API 38 >. 값 검사는 서비스가 한다 */
	public void changeRankLevel(int rankLevel) {
		this.rankLevel = rankLevel;
	}

	/** 관리자 정지 해제. 탈퇴 계정은 되살리지 않는다 */
	public void reactivate() {
		if (this.status == UserStatus.SUSPENDED) {
			this.status = UserStatus.ACTIVE;
		}
	}
	// === [FEAT account] END ===

	// === [FEAT password] owner:P1 | START ===
	/** 비밀번호 교체. 해시만 받는다(평문은 엔티티까지 오지 않는다) */
	public void changePassword(String newPasswordHash) {
		this.previousPasswordHash = this.passwordHash;
		this.passwordHash = newPasswordHash;
		this.mustChangePassword = false;
	}

	/** 관리자가 발급한 임시 비밀번호로 교체. 다음 로그인 때 화면이 변경을 요구한다 */
	public void assignTemporaryPassword(String temporaryPasswordHash) {
		this.previousPasswordHash = this.passwordHash;
		this.passwordHash = temporaryPasswordHash;
		this.mustChangePassword = true;
	}
	// === [FEAT password] END ===

		/** 잠금 중인가 < API 4.2 > */
	public boolean isLocked() {
		return lockedUntil != null && lockedUntil.isAfter(LocalDateTime.now());
	}

	/**
	 * 로그인 실패 기록 < API 4.2 >
	 * maxFailures 도달 시 lockMinutes 만큼 잠그고 카운트를 0으로 되돌린다.
	 * 카운트를 남겨두면 잠금이 풀린 직후 한 번만 틀려도 다시 잠긴다.
	 */
	public void recordLoginFailure(int maxFailures, int lockMinutes) {
		failedLoginCount++;
		if (failedLoginCount >= maxFailures) {
			lockedUntil = LocalDateTime.now().plusMinutes(lockMinutes);
			failedLoginCount = 0;
		}
	}

	/** 로그인 성공 — 카운트와 잠금 해제 */
	public void recordLoginSuccess() {
		failedLoginCount = 0;
		lockedUntil = null;
	}
}
