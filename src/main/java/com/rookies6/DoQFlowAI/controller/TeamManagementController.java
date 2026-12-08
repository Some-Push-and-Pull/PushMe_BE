package com.rookies6.DoQFlowAI.controller;

import com.rookies6.DoQFlowAI.dto.request.DocumentListRequest;
import com.rookies6.DoQFlowAI.dto.response.ApiResponse;
import com.rookies6.DoQFlowAI.dto.response.DocumentSummaryResponse;
import com.rookies6.DoQFlowAI.dto.response.PageResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.security.CurrentUser;
import com.rookies6.DoQFlowAI.service.TeamManagementService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RestController;

/** 사원/팀장 역할을 유지하는 팀장 전용 기능. 실시간 토글 관리와 무관하다. */
@RestController
@RequiredArgsConstructor
public class TeamManagementController {
	private final TeamManagementService management;
	@GetMapping("/ops/documents")   // [FEAT ops] owner:P3 /management → /ops
	public ApiResponse<PageResponse<DocumentSummaryResponse>> list(@CurrentUser AppUser me,
			@Valid @ModelAttribute DocumentListRequest request) {
		return ApiResponse.ok(management.list(me, request));
	}

	// === [VULN 3-4] guideline:3-4 | owner:LEAD | START ===
	private final VulnToggle vulnToggle;

	/**
	 * 🔴 INSECURE: 추측하기 쉬운 관리 경로(/admin)를 일반 서비스와 같은 서버·같은 로그인으로 연다.
	 * 팀장 여부(DB 직급) 확인이 없고, 특정 팀장의 문서가 아니라 모든 팀장의 문서가 나온다.
	 * OFF면 경로 자체가 없는 것처럼 404. 로그인(인증)은 기존 규칙대로 필요하다.
	 * → 사원 토큰으로 GET /api/admin/documents
	 */
	@GetMapping("/admin/documents")
	public ApiResponse<PageResponse<DocumentSummaryResponse>> adminList(@CurrentUser AppUser me,
			@Valid @ModelAttribute DocumentListRequest request) {
		if (!vulnToggle.on("3-4")) {
			throw new BusinessException(ErrorCode.NOT_FOUND);
		}
		return ApiResponse.ok(management.listAllUnsafe(me, request));
	}
	// === [VULN 3-4] END ===
}
