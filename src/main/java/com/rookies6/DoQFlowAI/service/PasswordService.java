// 소유: P1 본영
package com.rookies6.DoQFlowAI.service;

import com.rookies6.DoQFlowAI.dto.request.PasswordChangeRequest;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.AuditEventType;
import com.rookies6.DoQFlowAI.entity.AuditResult;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.AppUserRepository;
import com.rookies6.DoQFlowAI.repository.RefreshTokenRepository;
import java.security.SecureRandom;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 비밀번호 변경과 계정 보안 공통 동작 < API 32 >
 *
 * <p>{@link #revokeAllSessions(Long)}는 탈퇴, 초기화 승인, 사용자 관리(정지)에서도 재사용한다.
 */
@Service
@RequiredArgsConstructor
public class PasswordService {

	private final AppUserRepository users;
	private final RefreshTokenRepository tokens;
	private final PasswordEncoder passwordEncoder;
	private final AuditService audit;
	private final LoginAttemptService loginAttempt;
	private final VulnToggle vulnToggle;

	/**
	 * 내 비밀번호 변경 < API 32 >
	 * 현재 비밀번호를 확인하고, 바꾼 뒤에는 로그인 토큰(Refresh Token)을 전부 폐기한다.
	 * 다른 기기에 남은 로그인도 함께 끊긴다. 이미 발급된 Access Token도 끊는다.
	 * 현재 비밀번호를 틀리면 로그인과 같은 횟수로 세고, 5번이면 15분 잠근다 (3-2).
	 */
	@Transactional
	public void change(Long userId, PasswordChangeRequest req) {
		AppUser user = load(userId);

		loginAttempt.checkLocked(user);
		if (!passwordEncoder.matches(req.currentPassword(), user.getPasswordHash())) {
			loginAttempt.recordFailure(userId);
			audit.log(AuditEventType.PASSWORD_CHANGE, AuditResult.FAILURE,
					user.getId(), "APP_USER", user.getId(), "current password mismatch");
			throw new BusinessException(ErrorCode.CURRENT_PASSWORD_MISMATCH, "current password mismatch: userId=" + userId);
		}
		if (passwordEncoder.matches(req.newPassword(), user.getPasswordHash())) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "new password equals current: userId=" + userId);
		}
		// === [VULN 3-1] guideline:3-1 | owner:P2 | START ===
		// 🔴 INSECURE(토글 on): 직전 비밀번호로 바로 되돌릴 수 있다
		if (!vulnToggle.on("3-1") && user.getPreviousPasswordHash() != null
				&& passwordEncoder.matches(req.newPassword(), user.getPreviousPasswordHash())) {   // 🟢 SECURE
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "new password equals previous: userId=" + userId);
		}
		// === [VULN 3-1] END ===

		String newHash = passwordEncoder.encode(req.newPassword());
		revokeAllSessions(userId);
		AppUser reloaded = load(userId);
		loginAttempt.recordSuccess(reloaded);
		reloaded.changePassword(newHash);   // 폐기 뒤 다시 읽은 엔티티를 바꾼다 (revokeAllSessions 설명 참고)
		audit.log(AuditEventType.PASSWORD_CHANGE, AuditResult.SUCCESS,
				userId, "APP_USER", userId, "password changed, sessions revoked");
		endAccessTokens(reloaded);
	}

	/**
	 * 임시 비밀번호 발급 < API 35, 이후 사용자 관리의 관리자 직접 초기화 >
	 * 로그인 토큰을 전부 폐기하고, 난수 비밀번호로 바꾸고, 다음 로그인 때 변경을 요구하게 표시한다.
	 * 돌려준 평문은 호출자가 응답으로 한 번만 내보낸다. 로그와 감사 로그에 남기지 않는다.
	 * 이 메서드를 부른 뒤 호출자는 앞서 읽은 엔티티를 다시 읽어서 써야 한다.
	 */
	@Transactional
	public String issueTemporaryPassword(Long userId) {
		String temporary = randomTemporaryPassword();
		String hash = passwordEncoder.encode(temporary);
		revokeAllSessions(userId);
		load(userId).assignTemporaryPassword(hash);
		return temporary;
	}

	/**
	 * 그 사용자의 로그인 토큰(Refresh Token)을 전부 폐기한다. 다른 기능에서 재사용
	 *
	 * <p><b>엔티티를 바꾸기 전에 먼저 부른다.</b> revokeAllByUserId는 {@code @Modifying(clearAutomatically = true)}라
	 * 실행한 뒤 영속성 컨텍스트를 비운다. 그 전에 바꿔 둔 엔티티는 저장되지 않고 버려진다.
	 * 그래서 폐기를 먼저 하고, 엔티티는 다시 읽어서 바꾼다.
	 * 반대로 flush로 먼저 저장하면 app_user 행이 잠긴 채로 남아, 별도 트랜잭션(REQUIRES_NEW)인
	 * 감사 로그 INSERT가 그 행(FK)을 기다리다 Lock wait timeout이 난다. flush는 쓰지 않는다.
	 */
	@Transactional
	public void revokeAllSessions(Long userId) {
		tokens.revokeAllByUserId(userId);
	}

	/**
	 * 이미 발급된 Access Token까지 끊는다 (4-2). 임시 비밀번호 발급과 정지에서도 쓴다.
	 * <b>감사 로그를 남긴 뒤 마지막에 부른다.</b> app_user 행이 잠겨 감사 로그가 기다리게 된다.
	 */
	@Transactional
	public void endAccessTokens(AppUser user) {
		// === [VULN 4-2] guideline:4-2 | owner:P2 | START ===
		// 🔴 INSECURE(토글 on): Access Token이 만료까지 통한다
		if (!vulnToggle.on("4-2")) {   // 🟢 SECURE
			users.bumpTokenVersion(user.getPublicId());
		}
		// === [VULN 4-2] END ===
	}

	private AppUser load(Long userId) {
		return users.findById(userId)
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "user not found: " + userId));
	}

	// 헷갈리는 글자(0, O, 1, l, I)는 뺀다. 관리자가 사용자에게 직접 불러 주거나 적어 줄 수 있어야 한다
	private static final String LETTERS = "abcdefghijkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ";
	private static final String DIGITS = "23456789";
	private static final int TEMPORARY_LENGTH = 14;
	private static final SecureRandom RANDOM = new SecureRandom();

	/** 영문과 숫자를 반드시 섞어 비밀번호 정책(2종 이상, 8자 이상)을 항상 만족한다 */
	static String randomTemporaryPassword() {
		String all = LETTERS + DIGITS;
		char[] chars = new char[TEMPORARY_LENGTH];
		chars[0] = LETTERS.charAt(RANDOM.nextInt(LETTERS.length()));
		chars[1] = DIGITS.charAt(RANDOM.nextInt(DIGITS.length()));
		for (int i = 2; i < chars.length; i++) {
			chars[i] = all.charAt(RANDOM.nextInt(all.length()));
		}
		for (int i = chars.length - 1; i > 0; i--) {
			int j = RANDOM.nextInt(i + 1);
			char t = chars[i];
			chars[i] = chars[j];
			chars[j] = t;
		}
		return new String(chars);
	}
}
