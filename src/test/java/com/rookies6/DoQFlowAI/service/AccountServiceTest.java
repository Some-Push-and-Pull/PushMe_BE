// 소유: P1 본영
package com.rookies6.DoQFlowAI.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.rookies6.DoQFlowAI.dto.request.AccountWithdrawRequest;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.UserStatus;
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

/** 계정 탈퇴 단위 테스트 < API 36 > — 토글 OFF 기준 */
class AccountServiceTest {

	private AppUserRepository users;
	private RefreshTokenRepository tokens;
	private PasswordEncoder encoder;
	private AccountService service;
	private AppUser staff;
	private AppUser other;
	private AppUser admin;

	@BeforeEach
	void setUp() {
		users = mock(AppUserRepository.class);
		tokens = mock(RefreshTokenRepository.class);
		AuditService audit = mock(AuditService.class);
		encoder = new BCryptPasswordEncoder(4);
		PasswordService passwordService = new PasswordService(users, tokens, encoder, audit,
				mock(LoginAttemptService.class), mock(VulnToggle.class));
		service = new AccountService(users, encoder, passwordService, audit, mock(VulnToggle.class),
				mock(LoginAttemptService.class));

		staff = user(1L, "staff@example.com", 1);
		other = user(3L, "other@example.com", 1);
		admin = user(2L, "admin@pushme.md", 3);
	}

	private AppUser user(long id, String email, int rankLevel) {
		AppUser u = AppUser.builder().email(email).passwordHash(encoder.encode("myPass123"))
				.name("이름").rankLevel(rankLevel).build();
		ReflectionTestUtils.setField(u, "id", id);
		when(users.findById(id)).thenReturn(Optional.of(u));
		return u;
	}

	@Test
	void withdrawsSelfAndRevokesSessions() {
		service.withdraw(staff, new AccountWithdrawRequest("myPass123", null));

		assertThat(staff.getStatus()).isEqualTo(UserStatus.WITHDRAWN);
		InOrder order = inOrder(tokens, users);
		order.verify(tokens).revokeAllByUserId(1L);
		order.verify(users).findById(1L);       // 폐기 뒤 다시 읽어서 상태 변경
	}

	@Test
	void wrongPasswordIsRejectedWithoutChange() {
		assertThatThrownBy(() -> service.withdraw(staff, new AccountWithdrawRequest("wrong123", null)))
				.isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).getErrorCode())
				.isEqualTo(ErrorCode.CURRENT_PASSWORD_MISMATCH);
		assertThat(staff.getStatus()).isEqualTo(UserStatus.ACTIVE);
		verify(tokens, never()).revokeAllByUserId(anyLong());
	}

	@Test
	void adminCannotWithdraw() {
		assertThatThrownBy(() -> service.withdraw(admin, new AccountWithdrawRequest("myPass123", null)))
				.isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).getErrorCode())
				.isEqualTo(ErrorCode.FORBIDDEN);
		assertThat(admin.getStatus()).isEqualTo(UserStatus.ACTIVE);
	}

	@Test
	void bodyUserIdIsIgnoredWhenToggleOff() {
		// 4-3 OFF: 본문에 남의 UUID를 넣어도 본인만 탈퇴하고, 남의 계정은 그대로다
		service.withdraw(staff, new AccountWithdrawRequest("myPass123", other.getPublicId()));

		assertThat(staff.getStatus()).isEqualTo(UserStatus.WITHDRAWN);
		assertThat(other.getStatus()).isEqualTo(UserStatus.ACTIVE);
		verify(users, never()).findByPublicId(anyString());
		verify(tokens, never()).revokeAllByUserId(3L);
	}
}
