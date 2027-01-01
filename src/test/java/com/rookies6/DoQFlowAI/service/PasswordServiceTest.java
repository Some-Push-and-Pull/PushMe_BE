// 소유: P1 본영
package com.rookies6.DoQFlowAI.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.rookies6.DoQFlowAI.dto.request.PasswordChangeRequest;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.AuditEventType;
import com.rookies6.DoQFlowAI.entity.AuditResult;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.AppUserRepository;
import com.rookies6.DoQFlowAI.repository.RefreshTokenRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

/** 비밀번호 변경 단위 테스트 < API 32 > — 가짜 Repository, 실제 BCrypt(빠른 강도) */
class PasswordServiceTest {

	private static final long USER_ID = 11L;

	private AppUserRepository users;
	private RefreshTokenRepository tokens;
	private AuditService audit;
	private PasswordEncoder encoder;
	private PasswordService service;
	private LoginAttemptService loginAttempt;
	private VulnToggle vulnToggle;
	private AppUser user;

	@BeforeEach
	void setUp() {
		users = mock(AppUserRepository.class);
		tokens = mock(RefreshTokenRepository.class);
		audit = mock(AuditService.class);
		encoder = new BCryptPasswordEncoder(4);
		loginAttempt = mock(LoginAttemptService.class);
		vulnToggle = mock(VulnToggle.class);   // 기본 false = 전부 OFF
		service = new PasswordService(users, tokens, encoder, audit, loginAttempt, vulnToggle);

		user = AppUser.builder().email("staff@example.com")
				.passwordHash(encoder.encode("oldPass123")).name("사원").rankLevel(1).build();
		ReflectionTestUtils.setField(user, "id", USER_ID);
		when(users.findById(USER_ID)).thenReturn(Optional.of(user));
	}

	@Test
	void changesPasswordAndRevokesAllSessions() {
		service.change(USER_ID, new PasswordChangeRequest("oldPass123", "newPass456"));

		assertThat(encoder.matches("newPass456", user.getPasswordHash())).isTrue();
		assertThat(user.isMustChangePassword()).isFalse();
		verify(tokens).revokeAllByUserId(USER_ID);
		verify(audit).log(eq(AuditEventType.PASSWORD_CHANGE), eq(AuditResult.SUCCESS),
				eq(USER_ID), eq("APP_USER"), eq(USER_ID), any());
	}

	@Test
	void wrongCurrentPasswordCountsAsLoginFailure() {
		assertThatThrownBy(() -> service.change(USER_ID, new PasswordChangeRequest("wrongPass1", "newPass456")))
				.isInstanceOf(BusinessException.class);
		verify(loginAttempt).checkLocked(user);
		verify(loginAttempt).recordFailure(USER_ID);
	}

	@Test
	void previousPasswordIsRejectedOnlyWhenToggleOff() {
		service.change(USER_ID, new PasswordChangeRequest("oldPass123", "newPass456"));
		PasswordChangeRequest back = new PasswordChangeRequest("newPass456", "oldPass123");

		assertThatThrownBy(() -> service.change(USER_ID, back)).isInstanceOf(BusinessException.class);

		when(vulnToggle.on("3-1")).thenReturn(true);
		service.change(USER_ID, back);
		assertThat(encoder.matches("oldPass123", user.getPasswordHash())).isTrue();
	}

	@Test
	void changeEndsAccessTokensOnlyWhenToggleOff() {
		service.change(USER_ID, new PasswordChangeRequest("oldPass123", "newPass456"));
		verify(users).bumpTokenVersion(user.getPublicId());
	}

	@Test
	void revokesSessionsBeforeChangingReloadedUser() {
		// revokeAllByUserId가 영속성 컨텍스트를 비우므로, 폐기 뒤에 사용자를 다시 읽어서 바꿔야 저장된다.
		// flush는 쓰지 않는다(감사 로그 REQUIRES_NEW와 app_user 행 잠금이 엇갈려 Lock wait timeout)
		service.change(USER_ID, new PasswordChangeRequest("oldPass123", "newPass456"));
		InOrder order = inOrder(users, tokens);
		order.verify(users).findById(USER_ID);
		order.verify(tokens).revokeAllByUserId(USER_ID);
		order.verify(users).findById(USER_ID);
		verify(users, never()).flush();
	}

	@Test
	void wrongCurrentPasswordIsRejectedWithoutChange() {
		String before = user.getPasswordHash();

		assertThatThrownBy(() -> service.change(USER_ID, new PasswordChangeRequest("wrong123", "newPass456")))
				.isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).getErrorCode())
				.isEqualTo(ErrorCode.CURRENT_PASSWORD_MISMATCH);

		assertThat(user.getPasswordHash()).isEqualTo(before);
		verify(tokens, never()).revokeAllByUserId(anyLong());
		verify(audit).log(eq(AuditEventType.PASSWORD_CHANGE), eq(AuditResult.FAILURE),
				eq(USER_ID), eq("APP_USER"), eq(USER_ID), any());
	}

	@Test
	void sameAsCurrentPasswordIsRejected() {
		assertThatThrownBy(() -> service.change(USER_ID, new PasswordChangeRequest("oldPass123", "oldPass123")))
				.isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).getErrorCode())
				.isEqualTo(ErrorCode.VALIDATION_ERROR);
		verify(tokens, never()).revokeAllByUserId(anyLong());
	}

	@Test
	void auditNeverContainsPassword() {
		service.change(USER_ID, new PasswordChangeRequest("oldPass123", "newPass456"));
		verify(audit, never()).log(any(), any(), any(), any(), any(),
				argThat(d -> d != null && (d.contains("newPass456") || d.contains("oldPass123"))));
	}
}
