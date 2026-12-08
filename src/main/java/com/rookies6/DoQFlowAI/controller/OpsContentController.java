// === [FEAT cms] owner:P3 | START ===
package com.rookies6.DoQFlowAI.controller;

import com.rookies6.DoQFlowAI.dto.request.BoardPostCreateRequest;
import com.rookies6.DoQFlowAI.dto.response.ApiResponse;
import com.rookies6.DoQFlowAI.dto.response.BoardPostDetailResponse;
import com.rookies6.DoQFlowAI.dto.response.OpsContentItemResponse;
import com.rookies6.DoQFlowAI.dto.response.PageResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.security.CurrentUser;
import com.rookies6.DoQFlowAI.service.OpsContentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 운영 관리 > 콘텐츠 관리 API (PUSHME.md 2차 확장 6-2) — 관리자 전용, 권한 판정은 OpsContentService
 *
 * <p>type: posts, board-comments, document-comments, polls, events
 */
@RestController
@RequestMapping("/ops/content")
@RequiredArgsConstructor
public class OpsContentController {

	private final OpsContentService opsContentService;

	/** 콘텐츠 목록 — 최신순, keyword는 제목 또는 본문 부분 일치 */
	@GetMapping("/{type}")
	public ApiResponse<PageResponse<OpsContentItemResponse>> list(@CurrentUser AppUser me,
			@PathVariable @Size(max = 30) String type,
			@RequestParam(required = false) @Size(max = 50) String keyword,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return ApiResponse.ok(opsContentService.list(me, type, keyword, page, size));
	}

	/** 콘텐츠 삭제 */
	@DeleteMapping("/{type}/{id}")
	public ApiResponse<Void> delete(@CurrentUser AppUser me,
			@PathVariable @Size(max = 30) String type,
			@PathVariable @Positive Long id) {
		opsContentService.delete(me, type, id);
		return ApiResponse.ok("삭제했어요.");
	}

	/** 게시글 작성(공지 포함) — category: 게시판 카테고리 경로 값 */
	@PostMapping("/posts/{category}")
	public ApiResponse<BoardPostDetailResponse> createPost(@CurrentUser AppUser me,
			@PathVariable @Size(max = 30) String category,
			@Valid @RequestBody BoardPostCreateRequest request) {
		return ApiResponse.ok(opsContentService.createPost(me, category, request));
	}
}
// === [FEAT cms] END ===
