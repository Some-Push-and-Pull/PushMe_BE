// 소유: P1 본영
package com.rookies6.DoQFlowAI.controller;

import com.rookies6.DoQFlowAI.dto.response.AdminStatsResponse;
import com.rookies6.DoQFlowAI.dto.response.ApiResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.security.CurrentUser;
import com.rookies6.DoQFlowAI.service.AdminStatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 관리자 운영 콘솔 API — ADMIN 역할 전용
 *
 * <p>[FEAT ops] owner:P3 운영 관리 경로는 /ops로 통일했다 (PUSHME.md 2차 확장 3단계).
 * /ops/stats, /ops/users/**, /ops/reset-requests/**, 팀장 문서 관리 /ops/documents.
 * 3-4 ON 전용 /admin/documents(TeamManagementController)만 예전 경로로 남는다.
 */
@RestController
@RequestMapping("/ops")   // [FEAT ops] owner:P3 /admin → /ops
@RequiredArgsConstructor
public class AdminConsoleController {

	private final AdminStatsService adminStatsService;

	/** < API 37 > 현황 통계 — ADMIN만 */
	@GetMapping("/stats")
	public ApiResponse<AdminStatsResponse> stats(@CurrentUser AppUser me) {
		return ApiResponse.ok(adminStatsService.stats(me));
	}
}
