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

import com.rookies6.DoQFlowAI.dto.request.RankChangeRequest;
import com.rookies6.DoQFlowAI.dto.response.AdminUserPasswordResetResponse;
import com.rookies6.DoQFlowAI.dto.response.AdminUserResponse;
import com.rookies6.DoQFlowAI.dto.response.PageResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.UserStatus;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.AdminUserRepository;
import com.rookies6.DoQFlowAI.repository.AppUserRepository;
import com.rookies6.DoQFlowAI.repository.RefreshTokenRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.data.domain.PageImpl;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

/** 사용자 관리 단위 테스트 < API 39~42 > — 토글 OFF 기준 */
class AdminUserServiceTest {

	private AppUserRepository users;
	private AdminUserRepository adminUsers;
	private RefreshTokenRepository tokens;
	private AuditService audit;
	private PasswordEncoder encoder;
	private AdminUserService service;
	private AppUser staff;
	private AppUser admin;

	@BeforeEach
	void setUp() {
		users = mock(AppUserRepository.class);
		adminUsers = mock(AdminUserRepository.class);
		tokens = mock(RefreshTokenRepository.class);
		audit = mock(AuditService.class);
		encoder = new BCryptPasswordEncoder(4);
		PasswordService passwordService = new PasswordService(users, tokens, encoder, audit,
				mock(LoginAttemptService.class), mock(VulnToggle.class));
		service = new AdminUserService(users, adminUsers, passwordService, new AdminGuard(), audit, mock(VulnToggle.class));

		staff = user(1L, "staff@example.com", 1);
		admin = user(2L, "admin@pushme.md", 3);
	}

	private AppUser user(long id, String email, int rankLevel) {
		AppUser u = AppUser.builder().email(email).passwordHash(encoder.encode("myPass123"))
				.name("이름").rankLevel(rankLevel).build();
		ReflectionTestUtils.setField(u, "id", id);
		when(users.findById(id)).thenReturn(Optional.of(u));
		when(users.findByPublicId(u.getPublicId())).thenReturn(Optional.of(u));
		return u;
	}

	@Test
	void nonAdminIsForbiddenEverywhere() {
		String id = staff.getPublicId();
		assertThatThrownBy(() -> service.list(staff, null, null, null, 0, 20)).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> service.suspend(staff, id)).isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN);
		assertThatThrownBy(() -> service.unsuspend(staff, id)).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> service.resetPassword(staff, id)).isInstanceOf(BusinessException.class);
		assertThat(staff.getStatus()).isEqualTo(UserStatus.ACTIVE);
	}

	@Test
	void adminAccountIsNotATarget() {
		assertThatThrownBy(() -> service.suspend(admin, admin.getPublicId()))
				.isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).getErrorCode())
				.isEqualTo(ErrorCode.USER_NOT_FOUND);
	}

	@Test
	void listShowsMaskedEmailAndUuid() {
		when(adminUsers.search(any(), any(), any(), any())).thenReturn(new PageImpl<>(List.of(staff)));

		PageResponse<?> page = service.list(admin, null, null, "  ", 0, 20);

		AdminUserResponse row = (AdminUserResponse) page.content().get(0);
		assertThat(row.userId()).isEqualTo(staff.getPublicId());
		assertThat(row.maskedEmail()).isEqualTo("st***@example.com");
		verify(adminUsers).search(any(), any(), argThat(q -> q == null), any());
	}

	@Test
	void suspendRevokesSessionsThenChangesReloadedUser() {
		AdminUserResponse row = (AdminUserResponse) service.suspend(admin, staff.getPublicId());

		assertThat(row.status()).isEqualTo("SUSPENDED");
		InOrder order = inOrder(tokens, users);
		order.verify(tokens).revokeAllByUserId(1L);
		order.verify(users).findById(1L);
	}

	@Test
	void suspendEndsAccessTokensAfterAuditLog() {
		service.suspend(admin, staff.getPublicId());

		InOrder order = inOrder(audit, users);
		order.verify(audit).log(any(), any(), any(), any(), any(), any());
		order.verify(users).bumpTokenVersion(staff.getPublicId());
	}

	@Test
	void suspendOnlyFromActiveAndUnsuspendOnlyFromSuspended() {
		assertThatThrownBy(() -> service.unsuspend(admin, staff.getPublicId()))
				.extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR);

		staff.withdraw();
		assertThatThrownBy(() -> service.suspend(admin, staff.getPublicId()))
				.extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR);
		staff.suspend();   // 엔티티도 탈퇴 계정을 정지로 바꾸지 않는다
		assertThat(staff.getStatus()).isEqualTo(UserStatus.WITHDRAWN);
		verify(tokens, never()).revokeAllByUserId(anyLong());
	}

	@Test
	void unsuspendReactivates() {
		staff.suspend();
		AdminUserResponse row = (AdminUserResponse) service.unsuspend(admin, staff.getPublicId());
		assertThat(row.status()).isEqualTo("ACTIVE");
	}

	@Test
	void resetPasswordIssuesTemporaryPasswordOnce() {
		AdminUserPasswordResetResponse result = service.resetPassword(admin, staff.getPublicId());

		assertThat(result.userId()).isEqualTo(staff.getPublicId());
		assertThat(result.tempPassword()).hasSize(14);
		assertThat(encoder.matches(result.tempPassword(), staff.getPasswordHash())).isTrue();
		assertThat(staff.isMustChangePassword()).isTrue();
		verify(tokens).revokeAllByUserId(1L);
		verify(audit, never()).log(any(), any(), any(), any(), any(),
				argThat(d -> d != null && d.contains(result.tempPassword())));
	}

	// ===== 직급 변경 < API 38 > =====

	@Test
	void adminChangesRankOnly() {
		AdminUserResponse row = (AdminUserResponse) service.changeRank(admin, staff.getPublicId(), new RankChangeRequest(2));
		assertThat(row.rankLevel()).isEqualTo(2);
		assertThat(staff.isAdmin()).isFalse();   // 관리자로 바뀌지 않음
	}

	@Test
	void nonAdminCannotChangeRank() {
		assertThatThrownBy(() -> service.changeRank(staff, staff.getPublicId(), new RankChangeRequest(2)))
				.extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN);
		assertThat(staff.getRankLevel()).isEqualTo(1);
	}

	@Test
	void invalidRankAndWithdrawnAreRejected() {
		for (int bad : new int[] {0, 3, -1}) {
			assertThatThrownBy(() -> service.changeRank(admin, staff.getPublicId(), new RankChangeRequest(bad)))
					.extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR);
		}
		staff.withdraw();
		assertThatThrownBy(() -> service.changeRank(admin, staff.getPublicId(), new RankChangeRequest(2)))
				.extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR);
		assertThat(staff.getRankLevel()).isEqualTo(1);
	}

	@Test
	void adminAccountRankCannotChange() {
		assertThatThrownBy(() -> service.changeRank(admin, admin.getPublicId(), new RankChangeRequest(2)))
				.extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.USER_NOT_FOUND);
	}
}
