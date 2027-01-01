package com.rookies6.DoQFlowAI.controller;

import com.rookies6.DoQFlowAI.dto.request.LoginRequest;
import com.rookies6.DoQFlowAI.dto.request.SignupRequest;
import com.rookies6.DoQFlowAI.dto.request.TokenRequest;
import com.rookies6.DoQFlowAI.dto.response.ApiResponse;
import com.rookies6.DoQFlowAI.dto.response.SignupResponse;
import com.rookies6.DoQFlowAI.dto.response.TokenDebugResponse;
import com.rookies6.DoQFlowAI.dto.response.TokenResponse;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.security.RefreshTokenCookie;
import com.rookies6.DoQFlowAI.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 인증 API < API 4 > — 전부 SecurityConfig의 PUBLIC_PATHS거나 Refresh Token 기반이다
 *
 * Refresh Token은 HttpOnly 쿠키(RefreshTokenCookie)로만 주고받는다. 응답 본문에는 Access Token만 있다.
 * 재발급·로그아웃은 요청 본문 없이 호출하고, 브라우저가 쿠키를 자동으로 붙인다.
 * 회전·재사용 탐지·감사 로그는 AuthService가 그대로 한다.
 */
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

	private final AuthService authService;
	private final RefreshTokenCookie refreshCookie;
	private final VulnToggle vulnToggle;

	@PostMapping("/signup")
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<SignupResponse> signup(@Valid @RequestBody SignupRequest request) {
		// === [VULN 3-3] guideline:3-3 | owner:P2 | START ===
		// 🔴 INSECURE(토글 on): 새 가입에만 완료 문구 / 🟢 SECURE: 이미 있는 이메일과 같은 문구
		String message = vulnToggle.on("3-3") ? "가입이 완료되었습니다." : "가입 요청을 처리했습니다. 로그인해 주세요. 이미 가입한 적이 있다면 기존 비밀번호를 사용해 주세요.";
		// === [VULN 3-3] END ===
		return ApiResponse.ok(authService.signup(request), message);
	}

	/** 로그인 — 본문 { accessToken, name, rankLevel } + Refresh Token 쿠키 */
	@PostMapping("/login")
	public ApiResponse<?> login(@Valid @RequestBody LoginRequest request,
			HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
		TokenResponse tokens = authService.login(request);
		httpResponse.addHeader(HttpHeaders.SET_COOKIE, refreshCookie.issue(httpRequest, tokens.refreshToken()));
		// === [VULN 5-2] guideline:5-2 | owner:P2 | START ===
		if (vulnToggle.on("5-2")) {   // 🔴 INSECURE
			// refreshToken을 응답 본문에 노출, HttpOnly 쿠키 원칙 무력화
			return ApiResponse.ok(TokenDebugResponse.of(tokens));
		}
		// 🟢 SECURE (원본 그대로)
		return ApiResponse.ok(tokens);
		// === [VULN 5-2] END ===
	}

	/**
	 * 재발급 — 쿠키의 Refresh Token으로 새 Access Token과 새 Refresh Token 쿠키를 내린다 (회전).
	 * 쿠키가 없거나 무효면 401이고 쿠키를 지운다. 화면은 새로고침 직후 이것으로 로그인 상태를 되살린다.
	 */
	@PostMapping("/refresh")
	public ApiResponse<TokenResponse> refresh(
			@CookieValue(name = RefreshTokenCookie.NAME, required = false) String refreshToken,
			HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
		if (refreshToken == null || refreshToken.isBlank()) {
			throw new BusinessException(ErrorCode.UNAUTHORIZED, "no refresh token cookie");
		}
		TokenResponse tokens;
		try {
			tokens = authService.refresh(new TokenRequest(refreshToken));
		} catch (BusinessException e) {
			// 만료·폐기·재사용 탐지 — 더 쓸 수 없는 쿠키는 지운다
			httpResponse.addHeader(HttpHeaders.SET_COOKIE, refreshCookie.clear(httpRequest));
			throw e;
		}
		httpResponse.addHeader(HttpHeaders.SET_COOKIE, refreshCookie.issue(httpRequest, tokens.refreshToken()));
		return ApiResponse.ok(tokens);
	}

	// === [VULN 1-5] guideline:1-5 | owner:LEAD | START ===
	/**
	 * 🔴 INSECURE: 검증되지 않은 서버 리다이렉트. 목적지(to)를 화이트리스트와 대조하지 않고 302로 보낸다.
	 * OFF면 경로 자체가 없는 것처럼 404. SecurityConfig에서 토글 ON일 때만 인증 없이 열린다 (피싱 링크 시나리오).
	 * → GET /api/auth/go?to=https://evil.example/login
	 */
	@GetMapping("/go")
	public ResponseEntity<Void> go(@RequestParam("to") String to) {
		if (!vulnToggle.on("1-5")) {
			throw new BusinessException(ErrorCode.NOT_FOUND);
		}
		try {
			return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(to)).build();
		} catch (IllegalArgumentException e) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "invalid redirect target");
		}
	}
	// === [VULN 1-5] END ===

	/** 로그아웃 — Access Token과 쿠키의 Refresh Token을 폐기하고 쿠키를 지운다. 쿠키가 없어도 성공 (멱등) */
	@PostMapping("/logout")
	public ApiResponse<Void> logout(
			@CookieValue(name = RefreshTokenCookie.NAME, required = false) String refreshToken,
			HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
		if (httpRequest.getUserPrincipal() != null) {
			authService.endAccessTokens(httpRequest.getUserPrincipal().getName());   // getName()은 publicId
		}
		if (refreshToken != null && !refreshToken.isBlank()) {
			authService.logout(new TokenRequest(refreshToken));
		}
		httpResponse.addHeader(HttpHeaders.SET_COOKIE, refreshCookie.clear(httpRequest));
		return ApiResponse.ok("로그아웃되었습니다.");
	}
}
