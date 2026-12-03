// 소유: P1 본영
package com.rookies6.DoQFlowAI.controller;

import com.rookies6.DoQFlowAI.dto.request.AccountWithdrawRequest;
import com.rookies6.DoQFlowAI.dto.request.PasswordChangeRequest;
import com.rookies6.DoQFlowAI.dto.response.ApiResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.security.CurrentUser;
import com.rookies6.DoQFlowAI.security.RefreshTokenCookie;
import com.rookies6.DoQFlowAI.service.AccountService;
import com.rookies6.DoQFlowAI.service.PasswordService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 내 계정 API (비밀번호 변경, 탈퇴) — 기존 UserController는 3-3 영역이라 수정하지 않고 따로 둔다
 */
@RestController
@RequestMapping("/account")
@RequiredArgsConstructor
public class AccountController {

	private final PasswordService passwordService;
	private final AccountService accountService;
	private final RefreshTokenCookie refreshCookie;

	/**
	 * < API 32 > 비밀번호 변경 — 본인만. 사용자 ID는 요청으로 받지 않는다.
	 * 성공하면 로그인 토큰을 전부 폐기하고 쿠키도 지운다. 화면은 다시 로그인하게 안내한다.
	 */
	@PutMapping("/password")
	public ApiResponse<Void> changePassword(@CurrentUser AppUser me,
			@Valid @RequestBody PasswordChangeRequest request,
			HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
		passwordService.change(me.getId(), request);
		httpResponse.addHeader(HttpHeaders.SET_COOKIE, refreshCookie.clear(httpRequest));
		return ApiResponse.ok("비밀번호가 변경되었습니다. 다시 로그인해 주세요.");
	}

	/**
	 * < API 36 > 계정 탈퇴 — 본인만. 사용자 ID는 받지 않는다(4-3 실습 분기 제외).
	 * 성공하면 로그인 토큰을 전부 폐기하고 쿠키도 지운다. 문서는 그대로 남는다.
	 */
	@PostMapping("/withdraw")
	public ApiResponse<Void> withdraw(@CurrentUser AppUser me,
			@Valid @RequestBody AccountWithdrawRequest request,
			HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
		accountService.withdraw(me, request);
		httpResponse.addHeader(HttpHeaders.SET_COOKIE, refreshCookie.clear(httpRequest));
		return ApiResponse.ok("탈퇴가 완료되었습니다.");
	}
}
