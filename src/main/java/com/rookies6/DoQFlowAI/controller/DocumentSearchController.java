// 소유: P2
package com.rookies6.DoQFlowAI.controller;

import com.rookies6.DoQFlowAI.dto.response.ApiResponse;
import com.rookies6.DoQFlowAI.dto.response.DocumentSummaryResponse;
import com.rookies6.DoQFlowAI.dto.response.PageResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.security.CurrentUser;
import com.rookies6.DoQFlowAI.service.DocumentSearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 문서 검색 < API 57 > — 로그인 사용자, 내가 볼 수 있는 문서만 */
@RestController
@RequiredArgsConstructor
public class DocumentSearchController {

	private final DocumentSearchService searchService;

	/** < API 57 > q 1~50자, sort는 createdAt,desc / createdAt,asc / name,asc, size 1~50 */
	@GetMapping("/documents/search")
	public ApiResponse<PageResponse<DocumentSummaryResponse>> search(
			@CurrentUser AppUser me,
			@RequestParam(required = false) String q,
			@RequestParam(defaultValue = "createdAt,desc") String sort,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size,
			@RequestParam(required = false) String scope) {
		return ApiResponse.ok(searchService.search(me, q, sort, page, size, scope));
	}
}
