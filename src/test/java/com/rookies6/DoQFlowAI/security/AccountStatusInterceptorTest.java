package com.rookies6.DoQFlowAI.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.UserRole;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.repository.AppUserRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

class AccountStatusInterceptorTest {

	private AppUserRepository users;
	private AccountStatusInterceptor interceptor;
	private AppUser user;

	@BeforeEach
	void setUp() {
		users = mock(AppUserRepository.class);
		interceptor = new AccountStatusInterceptor(users);
		user = AppUser.builder().email("a@test.com").passwordHash("hash")
				.name("name").rankLevel(1).role(UserRole.USER).build();
		ReflectionTestUtils.setField(user, "id", 1L);
		when(users.findByPublicId(user.getPublicId())).thenReturn(Optional.of(user));
		SecurityContextHolder.getContext().setAuthentication(
				new UsernamePasswordAuthenticationToken(user.getPublicId(), null, List.of()));
	}

	@AfterEach
	void tearDown() {
		SecurityContextHolder.clearContext();
	}

	private boolean call() {
		return interceptor.preHandle(new MockHttpServletRequest(), new MockHttpServletResponse(), new Object());
	}

	@Test
	void 활성_계정은_통과() {
		assertThat(call()).isTrue();
	}

	@Test
	void 정지_계정은_401() {
		user.suspend();
		assertThatThrownBy(this::call).isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED);
	}

	@Test
	void 탈퇴_계정은_401() {
		user.withdraw();
		assertThatThrownBy(this::call).isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED);
	}

	@Test
	void 토큰_없는_요청은_통과() {
		SecurityContextHolder.clearContext();
		assertThat(call()).isTrue();
	}
}
