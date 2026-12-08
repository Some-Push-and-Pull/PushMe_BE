// 소유: P1 본영
package com.rookies6.DoQFlowAI.controller;

import com.rookies6.DoQFlowAI.dto.request.RankChangeRequest;
import com.rookies6.DoQFlowAI.dto.response.AdminUserPasswordResetResponse;
import com.rookies6.DoQFlowAI.dto.response.ApiResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.UserStatus;
import com.rookies6.DoQFlowAI.security.CurrentUser;
import com.rookies6.DoQFlowAI.service.AdminUserService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 관리자 사용자 관리 API < API 39~42 >, 직급 변경 < API 38 > — 모두 ADMIN만, 경로의 userId는 publicId(UUID)
 */
@RestController
@RequestMapping("/ops/users")   // [FEAT ops] owner:P3 /admin/users → /ops/users
@RequiredArgsConstructor
public class AdminUserController {

	private final AdminUserService adminUserService;

	/** < API 39 > 사용자 목록 — status(ACTIVE, SUSPENDED, WITHDRAWN), rank(1, 2), q(이름) */
	@GetMapping
	public ApiResponse<?> list(@CurrentUser AppUser me,
			@RequestParam(required = false) UserStatus status,
			@RequestParam(required = false) @Min(1) @Max(2) Integer rank,
			@RequestParam(required = false) @Size(max = 50) String q,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return ApiResponse.ok(adminUserService.list(me, status, rank, q, page, size));
	}

	/** < API 40 > 정지 — 정상 계정만, 그 사용자 로그인 토큰 전부 폐기 */
	@PostMapping("/{userId}/suspend")
	public ApiResponse<?> suspend(@CurrentUser AppUser me, @PathVariable @Size(max = 36) String userId) {
		return ApiResponse.ok(adminUserService.suspend(me, userId), "계정을 정지했어요.");
	}

	/** < API 41 > 정지 해제 — 정지 계정만 */
	@PostMapping("/{userId}/unsuspend")
	public ApiResponse<?> unsuspend(@CurrentUser AppUser me, @PathVariable @Size(max = 36) String userId) {
		return ApiResponse.ok(adminUserService.unsuspend(me, userId), "정지를 해제했어요.");
	}

	/** < API 42 > 관리자 직접 비밀번호 초기화 — 응답의 tempPassword는 이번 한 번만 볼 수 있다 */
	@PostMapping("/{userId}/reset-password")
	public ApiResponse<AdminUserPasswordResetResponse> resetPassword(@CurrentUser AppUser me,
			@PathVariable @Size(max = 36) String userId) {
		return ApiResponse.ok(adminUserService.resetPassword(me, userId),
				"임시 비밀번호는 지금 한 번만 볼 수 있어요. 사용자에게 직접 전달해 주세요.");
	}

	/** < API 38 > 직급 변경 — ADMIN만, 요청 { rankLevel: 1 | 2 }, 응답은 39 항목 */
	@PatchMapping("/{userId}/rank")
	public ApiResponse<?> changeRank(@CurrentUser AppUser me, @PathVariable @Size(max = 36) String userId,
			@Valid @RequestBody RankChangeRequest request) {
		return ApiResponse.ok(adminUserService.changeRank(me, userId, request), "직급을 변경했어요.");
	}
}
