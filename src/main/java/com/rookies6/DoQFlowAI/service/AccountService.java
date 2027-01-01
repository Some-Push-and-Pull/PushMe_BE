// 소유: P1 본영
package com.rookies6.DoQFlowAI.service;

import com.rookies6.DoQFlowAI.dto.request.AccountWithdrawRequest;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.AuditEventType;
import com.rookies6.DoQFlowAI.entity.AuditResult;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.exception.ForbiddenException;
import com.rookies6.DoQFlowAI.exception.UserNotFoundException;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.AppUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 계정 탈퇴 < API 36 >
 *
 * <p>행은 지우지 않고 상태만 WITHDRAWN으로 바꾼다. 문서 등 하위 데이터는 그대로 둔다(스킬 §9-1 2번).
 * 탈퇴 뒤 로그인은 AuthService.ensureActive가 비밀번호 틀림과 같은 401로 막는다.
 */
@Service
@RequiredArgsConstructor
public class AccountService {

	private final AppUserRepository users;
	private final PasswordEncoder passwordEncoder;
	private final PasswordService passwordService;
	private final AuditService audit;
	private final VulnToggle vulnToggle;
	private final LoginAttemptService loginAttempt;

	@Transactional
	public void withdraw(AppUser me, AccountWithdrawRequest req) {
		AppUser self = load(me.getId());
		AppUser target;
		// === [VULN 4-3] guideline:4-3 | owner:P1 | START ===
		if (vulnToggle.on("4-3") && req.userId() != null && !req.userId().isBlank()) {   // 🔴 INSECURE
			// 요청 본문의 userId(UUID)를 그대로 믿고 그 계정을 탈퇴시킨다. 비밀번호는 내 것만 확인한다
			target = users.findByPublicId(req.userId())
					.orElseThrow(() -> new UserNotFoundException("withdraw target not found"));
		} else {                                                                          // 🟢 SECURE
			target = self;   // 로그인 사용자 본인만. 본문의 userId는 읽지 않는다
		}
		// === [VULN 4-3] END ===

		if (target.isAdmin()) {
			throw new ForbiddenException("admin account cannot withdraw: userId=" + target.getId());
		}
		loginAttempt.checkLocked(self);   // 재확인 실패도 로그인과 같은 횟수로 센다 (3-2)
		if (!passwordEncoder.matches(req.currentPassword(), self.getPasswordHash())) {
			loginAttempt.recordFailure(self.getId());
			audit.log(AuditEventType.ACCOUNT_WITHDRAW, AuditResult.FAILURE,
					self.getId(), "APP_USER", target.getId(), "current password mismatch");
			throw new BusinessException(ErrorCode.CURRENT_PASSWORD_MISMATCH, "withdraw password mismatch: userId=" + self.getId());
		}

		Long targetId = target.getId();
		// 토큰 폐기가 영속성 컨텍스트를 비우므로, 폐기 뒤 다시 읽어서 상태를 바꾼다 (PasswordService.revokeAllSessions 참고)
		passwordService.revokeAllSessions(targetId);
		load(targetId).withdraw();
		audit.log(AuditEventType.ACCOUNT_WITHDRAW, AuditResult.SUCCESS,
				self.getId(), "APP_USER", targetId, "withdrawn, sessions revoked");
	}

	private AppUser load(Long userId) {
		return users.findById(userId)
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "user not found: " + userId));
	}
}
