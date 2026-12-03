// 소유: P1 본영
package com.rookies6.DoQFlowAI.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.rookies6.DoQFlowAI.dto.response.AdminStatsResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.PasswordResetStatus;
import com.rookies6.DoQFlowAI.entity.UserRole;
import com.rookies6.DoQFlowAI.entity.UserStatus;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.AdminStatsRepository;
import com.rookies6.DoQFlowAI.repository.PasswordResetRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 관리자 통계 단위 테스트 < API 37 > — 토글 OFF 기준 */
class AdminStatsServiceTest {

	private AdminStatsRepository statsRepository;
	private PasswordResetRequestRepository resetRequests;
	private AdminStatsService service;

	@BeforeEach
	void setUp() {
		statsRepository = mock(AdminStatsRepository.class);
		resetRequests = mock(PasswordResetRequestRepository.class);
		service = new AdminStatsService(statsRepository, resetRequests, new AdminGuard(), mock(VulnToggle.class));
	}

	private static AppUser user(UserRole role, int rankLevel) {
		return AppUser.builder().email("u@example.com").passwordHash("x").name("이름")
				.rankLevel(rankLevel).role(role).build();
	}

	@Test
	void staffAndLeadAreForbidden() {
		for (AppUser me : new AppUser[] {user(UserRole.USER, 1), user(UserRole.USER, 2)}) {
			assertThatThrownBy(() -> service.stats(me))
					.isInstanceOf(BusinessException.class)
					.extracting(e -> ((BusinessException) e).getErrorCode())
					.isEqualTo(ErrorCode.FORBIDDEN);
		}
		verify(statsRepository, never()).countDocuments();
	}

	@Test
	void adminGetsAgreedFields() {
		when(statsRepository.countUsers(UserRole.USER, UserStatus.WITHDRAWN)).thenReturn(12L);
		when(statsRepository.countDocuments()).thenReturn(34L);
		when(statsRepository.countVersionsSince(any())).thenReturn(5L);
		when(resetRequests.countByStatus(PasswordResetStatus.PENDING)).thenReturn(0L);

		AdminStatsResponse stats = service.stats(user(UserRole.ADMIN, 1));

		assertThat(stats).isEqualTo(new AdminStatsResponse(12, 34, 5, 0));
	}
}
