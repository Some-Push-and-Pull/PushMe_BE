package com.rookies6.DoQFlowAI.security;

import com.rookies6.DoQFlowAI.entity.UserStatus;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.repository.AppUserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

// === [FEAT account] owner:P1 | START ===
/**
 * 정지(SUSPENDED)·탈퇴(WITHDRAWN) 계정의 요청을 다음 요청부터 막는다 < R-2 >
 *
 * <p>정지·탈퇴 때 Refresh Token은 폐기되지만 이미 발급된 Access Token은 만료(15분)까지 유효하다.
 * CurrentUserResolver는 수정하지 않고, 컨트롤러 실행 전에 이 인터셉터가 상태만 확인한다.
 *
 * <p>401로 응답한다. FE는 401이면 재발급을 시도하고, 재발급도 막혀 있으므로 세션을 비우고 로그인 화면으로 보낸다.
 * 403이면 화면에 오류만 뜨고 로그인 상태가 남는다.
 *
 * <p>토큰이 없거나 사용자 행이 없으면 그냥 통과시킨다. 그 경우는 기존 흐름(EntryPoint, CurrentUserResolver)이 401을 만든다.
 */
@Component
@RequiredArgsConstructor
public class AccountStatusInterceptor implements HandlerInterceptor {

	private final AppUserRepository users;

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null
				|| !authentication.isAuthenticated()
				|| authentication instanceof AnonymousAuthenticationToken) {
			return true;
		}

		users.findByPublicId(authentication.getName())
				.filter(user -> user.getStatus() != UserStatus.ACTIVE)
				.ifPresent(user -> {
					throw new BusinessException(ErrorCode.UNAUTHORIZED,
							"inactive account(" + user.getStatus() + "): userId=" + user.getId());
				});
		return true;
	}
}
// === [FEAT account] END ===
