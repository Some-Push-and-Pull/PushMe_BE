// 소유: P1 본영
package com.rookies6.DoQFlowAI.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.rookies6.DoQFlowAI.dto.response.PasswordResetDecisionResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.PasswordResetFilter;
import com.rookies6.DoQFlowAI.entity.PasswordResetRequest;
import com.rookies6.DoQFlowAI.entity.PasswordResetStatus;
import com.rookies6.DoQFlowAI.entity.UserRole;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.AppUserRepository;
import com.rookies6.DoQFlowAI.repository.PasswordResetRequestRepository;
import com.rookies6.DoQFlowAI.repository.RefreshTokenRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

/** 비밀번호 초기화 요청과 승인 단위 테스트 < API 33~35 > — 토글 OFF 기준 */
class PasswordResetServiceTest {

	private AppUserRepository users;
	private PasswordResetRequestRepository requests;
	private RefreshTokenRepository tokens;
	private AuditService audit;
	private VulnToggle vulnToggle;
	private PasswordEncoder encoder;
	private PasswordResetService service;

	private AppUser staff;
	private AppUser admin;

	@BeforeEach
	void setUp() {
		users = mock(AppUserRepository.class);
		requests = mock(PasswordResetRequestRepository.class);
		tokens = mock(RefreshTokenRepository.class);
		audit = mock(AuditService.class);
		vulnToggle = mock(VulnToggle.class);          // 기본 false = 전부 OFF
		encoder = new BCryptPasswordEncoder(4);
		PasswordService passwordService = new PasswordService(users, tokens, encoder, audit);
		service = new PasswordResetService(users, requests, passwordService, new AdminGuard(), audit, vulnToggle);

		staff = user(1L, "staff@example.com", UserRole.USER);
		admin = user(2L, "admin@pushme.md", UserRole.ADMIN);
		when(users.getReferenceById(2L)).thenReturn(admin);
		when(users.getReferenceById(1L)).thenReturn(staff);
		when(users.findById(1L)).thenReturn(Optional.of(staff));
		when(users.findById(2L)).thenReturn(Optional.of(admin));
	}

	private AppUser user(long id, String email, UserRole role) {
		AppUser u = AppUser.builder().email(email).passwordHash(encoder.encode("oldPass123"))
				.name("이름").rankLevel(1).role(role).build();
		ReflectionTestUtils.setField(u, "id", id);
		return u;
	}

	private PasswordResetRequest pending(long id, AppUser target) {
		PasswordResetRequest r = PasswordResetRequest.of(target);
		ReflectionTestUtils.setField(r, "id", id);
		when(requests.findById(id)).thenReturn(Optional.of(r));
		return r;
	}

	@Test
	void unknownEmailIsSilentlyIgnored() {
		when(users.findByEmail("nobody@example.com")).thenReturn(Optional.empty());
		service.request("nobody@example.com");       // 예외 없음 = 가입 여부를 응답으로 알 수 없음
		verify(requests, never()).save(any());
	}

	@Test
	void requestIsSavedOnlyOnceWhilePending() {
		when(users.findByEmail("staff@example.com")).thenReturn(Optional.of(staff));
		when(requests.existsByUserIdAndStatus(1L, PasswordResetStatus.PENDING)).thenReturn(false);
		when(requests.save(any())).thenAnswer(inv -> inv.getArgument(0));
		service.request("staff@example.com");
		verify(requests).save(any());

		when(requests.existsByUserIdAndStatus(1L, PasswordResetStatus.PENDING)).thenReturn(true);
		service.request("staff@example.com");
		verify(requests).save(any());                // 두 번째는 저장 안 함
	}

	@Test
	void adminAccountCannotRequestReset() {
		when(users.findByEmail("admin@pushme.md")).thenReturn(Optional.of(admin));
		service.request("admin@pushme.md");
		verify(requests, never()).save(any());
	}

	@Test
	void nonAdminCannotApprove() {
		pending(10L, staff);
		assertThatThrownBy(() -> service.approve(staff, 10L))
				.isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).getErrorCode())
				.isEqualTo(ErrorCode.FORBIDDEN);
		verify(tokens, never()).revokeAllByUserId(anyLong());
	}

	@Test
	void nonAdminCannotListOrReject() {
		assertThatThrownBy(() -> service.list(staff, PasswordResetFilter.PENDING))
				.isInstanceOf(BusinessException.class);
		pending(11L, staff);
		assertThatThrownBy(() -> service.reject(staff, 11L))
				.isInstanceOf(BusinessException.class);
	}

	@Test
	void approveIssuesTemporaryPasswordOnce() {
		PasswordResetRequest request = pending(12L, staff);

		PasswordResetDecisionResponse result = service.approve(admin, 12L);

		assertThat(result.status()).isEqualTo("APPROVED");
		assertThat(result.requestId()).isEqualTo(12L);
		assertThat(result.maskedEmail()).isEqualTo("st***@example.com");
		assertThat(result.handledAt()).isNotNull();
		assertThat(result.tempPassword()).hasSizeGreaterThanOrEqualTo(12);
		assertThat(encoder.matches(result.tempPassword(), staff.getPasswordHash())).isTrue();
		assertThat(staff.isMustChangePassword()).isTrue();
		assertThat(request.getHandledBy()).isSameAs(admin);
		verify(tokens).revokeAllByUserId(1L);
		// 임시 비밀번호는 감사 로그에 남기지 않는다
		verify(audit, never()).log(any(), any(), any(), any(), any(),
				argThat(d -> d != null && d.contains(result.tempPassword())));
	}

	@Test
	void handledRequestCannotBeApprovedAgain() {
		PasswordResetRequest request = pending(13L, staff);
		request.reject(admin);
		assertThatThrownBy(() -> service.approve(admin, 13L))
				.isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).getErrorCode())
				.isEqualTo(ErrorCode.VALIDATION_ERROR);
	}

	@Test
	void temporaryPasswordAlwaysMixesLettersAndDigits() {
		for (int i = 0; i < 200; i++) {
			String p = PasswordService.randomTemporaryPassword();
			assertThat(p).hasSize(14).matches(".*[A-Za-z].*").matches(".*\\d.*");
		}
	}
}
