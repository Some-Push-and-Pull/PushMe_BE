// 소유: P1 본영
package com.rookies6.DoQFlowAI.service;

import com.rookies6.DoQFlowAI.dto.request.RankChangeRequest;
import com.rookies6.DoQFlowAI.dto.response.AdminUserDebugResponse;
import com.rookies6.DoQFlowAI.dto.response.AdminUserPasswordResetResponse;
import com.rookies6.DoQFlowAI.dto.response.AdminUserResponse;
import com.rookies6.DoQFlowAI.dto.response.PageResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.AuditEventType;
import com.rookies6.DoQFlowAI.entity.AuditResult;
import com.rookies6.DoQFlowAI.entity.RankLevel;
import com.rookies6.DoQFlowAI.entity.UserStatus;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.exception.UserNotFoundException;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.AdminUserRepository;
import com.rookies6.DoQFlowAI.repository.AppUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 관리자 사용자 관리 < API 39~42 >, 직급 변경 < API 38 > — 모두 관리자(직급 3)만, 대상은 일반 계정(사원, 팀장)만
 *
 * <p>대상은 경로의 userId(publicId, UUID)로 찾는다. 관리자 계정이거나 없으면 404.
 * 토큰 폐기는 상태를 바꾸기 전에 하고, 폐기 뒤 다시 읽어서 바꾼다(PasswordService.revokeAllSessions 참고).
 */
@Service
@RequiredArgsConstructor
public class AdminUserService {

	private final AppUserRepository users;
	private final AdminUserRepository adminUsers;
	private final PasswordService passwordService;
	private final AdminGuard adminGuard;
	private final AuditService audit;
	private final VulnToggle vulnToggle;

	/** < API 39 > 사용자 목록 — 일반 계정만, 최근 가입 순 */
	@Transactional(readOnly = true)
	public PageResponse<?> list(AppUser me, UserStatus status, Integer rank, String q, int page, int size) {
		adminGuard.requireAdmin(me);
		String keyword = (q == null || q.isBlank()) ? null : q.trim();
		PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
		return PageResponse.of(adminUsers.search(status, rank, keyword, pageable), this::view);
	}

	/** < API 40 > 정지 — 정상 계정만. 그 사용자 로그인 토큰 전부 폐기. 정지를 풀어도 예전 Access Token은 다시 통하지 않는다 */
	@Transactional
	public Object suspend(AppUser me, String userId) {
		// === [VULN 4-3] guideline:4-3 | owner:P1 | START ===
		if (!vulnToggle.on("4-3")) {   // 🟢 SECURE: 관리자 역할 확인
			adminGuard.requireAdmin(me);
		}
		// 🔴 INSECURE(토글 on): 정지 API만 역할 확인을 빠뜨려 일반 계정도 남을 정지시킨다
		// === [VULN 4-3] END ===
		AppUser target = targetOrThrow(userId);
		if (target.getStatus() != UserStatus.ACTIVE) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "suspend requires ACTIVE: " + target.getStatus());
		}
		Long targetId = target.getId();
		passwordService.revokeAllSessions(targetId);
		AppUser reloaded = load(targetId);
		reloaded.suspend();
		audit.log(AuditEventType.USER_SUSPEND, AuditResult.SUCCESS, me.getId(), "APP_USER", targetId, "suspended, sessions revoked");
		passwordService.endAccessTokens(reloaded);
		return view(reloaded);
	}

	/** < API 41 > 정지 해제 — 정지 계정만 */
	@Transactional
	public Object unsuspend(AppUser me, String userId) {
		adminGuard.requireAdmin(me);
		AppUser target = targetOrThrow(userId);
		if (target.getStatus() != UserStatus.SUSPENDED) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "unsuspend requires SUSPENDED: " + target.getStatus());
		}
		target.reactivate();
		audit.log(AuditEventType.USER_REACTIVATE, AuditResult.SUCCESS, me.getId(), "APP_USER", target.getId(), "reactivated");
		return view(target);
	}

	/** < API 42 > 관리자 직접 비밀번호 초기화 — 39 항목 + tempPassword(한 번만). 탈퇴 계정은 400 */
	@Transactional
	public AdminUserPasswordResetResponse resetPassword(AppUser me, String userId) {
		adminGuard.requireAdmin(me);
		AppUser target = targetOrThrow(userId);
		if (target.getStatus() == UserStatus.WITHDRAWN) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "withdrawn user cannot be reset");
		}
		Long targetId = target.getId();
		String temporary = passwordService.issueTemporaryPassword(targetId);
		AppUser reloaded = load(targetId);
		AdminUserResponse item = AdminUserResponse.of(reloaded);
		audit.log(AuditEventType.USER_PASSWORD_RESET_ISSUE, AuditResult.SUCCESS, me.getId(), "APP_USER", targetId,
				"temporary password issued, sessions revoked");
		passwordService.endAccessTokens(reloaded);
		return AdminUserPasswordResetResponse.of(item, temporary);
	}

	/**
	 * < API 38 > 직급 변경 — 관리자만. 관리자 승격(3)은 API로 할 수 없다.
	 * 관리자 계정은 대상 아님(404), 탈퇴 계정과 1, 2 외의 값은 400.
	 */
	@Transactional
	public Object changeRank(AppUser me, String userId, RankChangeRequest req) {
		// === [VULN 4-5] guideline:4-5 | owner:P1 | START ===
		if (!vulnToggle.on("4-5")) {   // 🟢 SECURE: 관리자 역할 확인
			adminGuard.requireAdmin(me);
		}
		// 🔴 INSECURE(토글 on): 일반 계정도 호출할 수 있어 자기 UUID로 팀장 승격
		// === [VULN 4-5] END ===
		AppUser target = targetOrThrow(userId);
		if (target.getStatus() == UserStatus.WITHDRAWN) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "withdrawn user rank cannot change");
		}
		int newRank = req.rankLevel();
		// === [VULN 1-3] guideline:1-3 | owner:P1 | START ===
		if (!vulnToggle.on("1-3") && newRank != RankLevel.STAFF.level() && newRank != RankLevel.LEAD.level()) {   // 🟢 SECURE
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "invalid rankLevel: " + newRank);
		}
		// 🔴 INSECURE(토글 on): 화면에 없는 직급 값도 검사 없이 넘긴다 (DB CHECK 1~2가 마지막에 거부해 500)
		// === [VULN 1-3] END ===
		int before = target.getRankLevel();
		target.changeRankLevel(newRank);
		audit.log(AuditEventType.RANK_CHANGE, AuditResult.SUCCESS, me.getId(), "APP_USER", target.getId(),
				"rank " + before + " -> " + newRank);
		return view(target);
	}

	/** 사용자 관리 응답 한 줄. 5-2 ON이면 전체 이메일과 해시를 그대로 내보낸다 */
	Object view(AppUser u) {
		// === [VULN 5-2] guideline:5-2 | owner:P1 | START ===
		if (vulnToggle.on("5-2")) {   // 🔴 INSECURE: 비밀번호 해시와 전체 이메일 노출
			return AdminUserDebugResponse.of(u);
		}
		return AdminUserResponse.of(u);   // 🟢 SECURE: 마스킹 이메일, 해시 없음
		// === [VULN 5-2] END ===
	}

	/** 경로의 UUID로 일반 계정을 찾는다. 없거나 관리자 계정이면 404 */
	AppUser targetOrThrow(String userId) {
		return users.findByPublicId(userId)
				.filter(u -> !u.isAdmin())
				.orElseThrow(() -> new UserNotFoundException("admin target not found"));
	}

	private AppUser load(Long id) {
		return users.findById(id).orElseThrow(() -> new UserNotFoundException("user disappeared: " + id));
	}
}
