// === [FEAT members] owner:P3 | START ===
package com.rookies6.DoQFlowAI.controller;

import com.rookies6.DoQFlowAI.dto.response.ApiResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.security.CurrentUser;
import com.rookies6.DoQFlowAI.service.OpsMemberService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 운영 관리 > 사원 조회 API (PUSHME.md 2차 확장 6-3) — 팀장 이상, 읽기 전용. 권한 판정은 OpsMemberService */
@RestController
@RequestMapping("/ops/members")
@RequiredArgsConstructor
public class OpsMemberController {

	private final OpsMemberService opsMemberService;

	/** 사원 목록 — keyword는 이름 부분 일치, 최근 가입순 */
	@GetMapping
	public ApiResponse<?> list(@CurrentUser AppUser me,
			@RequestParam(required = false) @Size(max = 50) String keyword,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return ApiResponse.ok(opsMemberService.list(me, keyword, page, size));
	}
}
// === [FEAT members] END ===
