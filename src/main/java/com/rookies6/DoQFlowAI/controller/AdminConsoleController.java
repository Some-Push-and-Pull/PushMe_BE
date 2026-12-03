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
 * <p>기존 팀장 화면 API(TeamManagementController의 /management/documents, 3-4 블록 안의 /admin/documents)와
 * 경로가 겹치지 않게 /admin/stats, /admin/users/**, /admin/reset-requests/**만 쓴다.
 */
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminConsoleController {

	private final AdminStatsService adminStatsService;

	/** < API 37 > 현황 통계 — ADMIN만 */
	@GetMapping("/stats")
	public ApiResponse<AdminStatsResponse> stats(@CurrentUser AppUser me) {
		return ApiResponse.ok(adminStatsService.stats(me));
	}
}
