// 소유: P1 본영
package com.rookies6.DoQFlowAI.controller;

import com.rookies6.DoQFlowAI.dto.request.PasswordResetRequestCreate;
import com.rookies6.DoQFlowAI.dto.response.ApiResponse;
import com.rookies6.DoQFlowAI.dto.response.PasswordResetDecisionResponse;
import com.rookies6.DoQFlowAI.dto.response.PasswordResetRequestResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.PasswordResetFilter;
import com.rookies6.DoQFlowAI.security.CurrentUser;
import com.rookies6.DoQFlowAI.service.PasswordResetService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 비밀번호 초기화 요청과 관리자 승인 API < API 33~35 > */
@RestController
@RequiredArgsConstructor
public class PasswordResetController {

	/** 가입 여부와 관계없이 같은 문구 (3-3 OFF) */
	static final String REQUEST_ACCEPTED_MESSAGE = "가입된 이메일이라면 관리자에게 초기화 요청이 전달됐어요.";

	private final PasswordResetService passwordResetService;

	/** < API 33 > 초기화 요청 — 로그인 없이 호출 (PUBLIC_PATHS /auth/reset-requests) */
	@PostMapping("/auth/reset-requests")
	public ApiResponse<Void> request(@Valid @RequestBody PasswordResetRequestCreate request) {
		passwordResetService.request(request.email());
		return ApiResponse.ok(REQUEST_ACCEPTED_MESSAGE);
	}

	/** < API 34 > 초기화 요청 목록 — ADMIN만. status는 PENDING(기본) 또는 HANDLED */
	@GetMapping("/ops/reset-requests")   // [FEAT ops] owner:P3 /admin → /ops
	public ApiResponse<List<PasswordResetRequestResponse>> list(@CurrentUser AppUser me,
			@RequestParam(defaultValue = "PENDING") PasswordResetFilter status) {
		return ApiResponse.ok(passwordResetService.list(me, status));
	}

	/** < API 35 > 승인 — ADMIN만. 응답의 tempPassword는 이번 한 번만 볼 수 있다 */
	@PostMapping("/ops/reset-requests/{requestId}/approve")
	public ApiResponse<PasswordResetDecisionResponse> approve(@CurrentUser AppUser me, @PathVariable Long requestId) {
		return ApiResponse.ok(passwordResetService.approve(me, requestId),
				"임시 비밀번호는 지금 한 번만 볼 수 있어요. 사용자에게 직접 전달해 주세요.");
	}

	/** < API 35 > 거절 — ADMIN만 */
	@PostMapping("/ops/reset-requests/{requestId}/reject")
	public ApiResponse<PasswordResetRequestResponse> reject(@CurrentUser AppUser me, @PathVariable Long requestId) {
		return ApiResponse.ok(passwordResetService.reject(me, requestId), "초기화 요청을 거절했어요.");
	}
}
