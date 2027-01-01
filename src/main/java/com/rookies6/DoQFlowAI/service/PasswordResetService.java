// 소유: P1 본영
package com.rookies6.DoQFlowAI.service;

import com.rookies6.DoQFlowAI.dto.response.PasswordResetDecisionResponse;
import com.rookies6.DoQFlowAI.dto.response.PasswordResetRequestResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.AuditEventType;
import com.rookies6.DoQFlowAI.entity.AuditResult;
import com.rookies6.DoQFlowAI.entity.PasswordResetFilter;
import com.rookies6.DoQFlowAI.entity.PasswordResetRequest;
import com.rookies6.DoQFlowAI.entity.PasswordResetStatus;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.exception.UserNotFoundException;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.AppUserRepository;
import com.rookies6.DoQFlowAI.repository.PasswordResetRequestRepository;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 비밀번호 초기화 요청과 관리자 승인 < API 33~35 >
 *
 * <p>흐름: 사용자가 이메일로 요청 → 관리자가 목록에서 승인 또는 거절 → 승인하면 임시 비밀번호를
 * 관리자 응답으로 한 번만 내려 준다 → 관리자가 사용자에게 직접 전달 → 사용자는 로그인 후 비밀번호 변경.
 * 메일을 쓰지 않으므로 lab과 AWS에서 같은 동작이다.
 */
@Service
@RequiredArgsConstructor
public class PasswordResetService {

	private final AppUserRepository users;
	private final PasswordResetRequestRepository requests;
	private final PasswordService passwordService;
	private final AdminGuard adminGuard;
	private final AuditService audit;
	private final VulnToggle vulnToggle;

	/**
	 * < API 33 > 초기화 요청 — 로그인 없이 부른다(SecurityConfig PUBLIC_PATHS)
	 *
	 * <p>🟢 가입 여부와 관계없이 같은 응답이다. 요청을 실제로 남기는 경우는 정상(ACTIVE) 일반 계정이고
	 * 대기 중인 요청이 없을 때뿐이다. 관리자 계정의 분실은 DB에서 처리한다(스킬 §9-2 B).
	 */
	@Transactional
	public void request(String rawEmail) {
		String email = rawEmail.trim();
		Optional<AppUser> found = users.findByEmail(email);

		// === [VULN 3-3] guideline:3-3 | owner:P1 | START ===
		if (vulnToggle.on("3-3") && found.isEmpty()) {   // 🔴 INSECURE
			// 없는 이메일이면 다른 응답(404)을 내려 가입 여부를 알려 준다
			throw new UserNotFoundException("reset request for unknown email");
		}
		// === [VULN 3-3] END ===

		// 🟢 SECURE: 아래는 결과와 관계없이 컨트롤러가 같은 문구로 응답한다
		if (found.isEmpty()) {
			audit.log(AuditEventType.PASSWORD_RESET_REQUEST, AuditResult.FAILURE, null, null, null,
					"unknown email: " + AuditService.maskEmail(email));
			return;
		}
		AppUser user = found.get();
		if (!user.isActive() || user.isAdmin()
				|| requests.existsByUserIdAndStatus(user.getId(), PasswordResetStatus.PENDING)) {
			audit.log(AuditEventType.PASSWORD_RESET_REQUEST, AuditResult.FAILURE, user.getId(), "APP_USER", user.getId(),
					"not requestable or already pending: " + AuditService.maskEmail(email));
			return;
		}
		PasswordResetRequest saved = requests.save(PasswordResetRequest.of(user));
		audit.log(AuditEventType.PASSWORD_RESET_REQUEST, AuditResult.SUCCESS, user.getId(),
				"PASSWORD_RESET_REQUEST", saved.getId(), "requested: " + AuditService.maskEmail(email));
	}

	/**
	 * < API 34 > 요청 목록 — 관리자만
	 * PENDING은 오래된 요청부터, HANDLED(승인 및 거절)는 최근 처리부터. 관리자 화면용이라 페이지를 나누지 않는다.
	 */
	@Transactional(readOnly = true)
	public List<PasswordResetRequestResponse> list(AppUser me, PasswordResetFilter filter) {
		adminGuard.requireAdmin(me);
		Sort sort = filter == PasswordResetFilter.PENDING
				? Sort.by(Sort.Direction.ASC, "requestedAt")
				: Sort.by(Sort.Direction.DESC, "handledAt");
		return requests.findByStatusIn(filter.statuses(), sort).stream()
				.map(PasswordResetRequestResponse::of)
				.toList();
	}

	/**
	 * < API 35 > 승인 — 관리자만. 34 항목에 tempPassword를 붙여 한 번만 돌려준다.
	 * 대상 사용자의 로그인 토큰은 전부 폐기되고, 다음 로그인 때 화면이 비밀번호 변경을 요구한다.
	 */
	@Transactional
	public PasswordResetDecisionResponse approve(AppUser me, Long requestId) {
		// === [VULN 3-4] guideline:3-4 | owner:P1 | START ===
		if (!vulnToggle.on("3-4")) {   // 🟢 SECURE: 관리자 역할 확인
			adminGuard.requireAdmin(me);
		}
		// 🔴 INSECURE(토글 on): 역할 확인 생략. 일반 사용자가 자기 요청을 스스로 승인해 임시 비밀번호를 받는다
		// === [VULN 3-4] END ===
		PasswordResetRequest request = pendingOrThrow(requestId);
		Long targetId = request.getUser().getId();
		// 임시 비밀번호 발급이 토큰 폐기로 영속성 컨텍스트를 비우므로, 요청은 그 뒤에 다시 읽어서 승인 처리한다
		String temporary = passwordService.issueTemporaryPassword(targetId);
		PasswordResetRequest handled = pendingOrThrow(requestId);
		handled.approve(users.getReferenceById(me.getId()));
		PasswordResetRequestResponse item = PasswordResetRequestResponse.of(handled);
		audit.log(AuditEventType.PASSWORD_RESET_APPROVE, AuditResult.SUCCESS, me.getId(),
				"PASSWORD_RESET_REQUEST", item.requestId(), "approved, temporary password issued, sessions revoked");
		passwordService.endAccessTokens(users.findById(targetId).orElseThrow());
		return PasswordResetDecisionResponse.of(item, temporary);
	}

	/** < API 35 > 거절 — 관리자만. 34 항목을 돌려준다 */
	@Transactional
	public PasswordResetRequestResponse reject(AppUser me, Long requestId) {
		adminGuard.requireAdmin(me);
		PasswordResetRequest request = pendingOrThrow(requestId);
		request.reject(users.getReferenceById(me.getId()));
		audit.log(AuditEventType.PASSWORD_RESET_REJECT, AuditResult.SUCCESS, me.getId(),
				"PASSWORD_RESET_REQUEST", request.getId(), "rejected");
		return PasswordResetRequestResponse.of(request);
	}

	/** 없는 요청은 404, 이미 처리한 요청은 400 */
	private PasswordResetRequest pendingOrThrow(Long requestId) {
		PasswordResetRequest request = requests.findById(requestId)
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "reset request not found: " + requestId));
		if (!request.isPending()) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "reset request already handled: " + requestId);
		}
		return request;
	}
}
