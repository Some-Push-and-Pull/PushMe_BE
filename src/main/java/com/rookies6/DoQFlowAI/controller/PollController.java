// 소유: P4 현준
package com.rookies6.DoQFlowAI.controller;

import com.rookies6.DoQFlowAI.dto.request.PollCreateRequest;
import com.rookies6.DoQFlowAI.dto.request.PollUpdateRequest;
import com.rookies6.DoQFlowAI.dto.request.PollVoteRequest;
import com.rookies6.DoQFlowAI.dto.response.ApiResponse;
import com.rookies6.DoQFlowAI.dto.response.PollDetailResponse;
import com.rookies6.DoQFlowAI.dto.response.PollListResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.security.CurrentUser;
import com.rookies6.DoQFlowAI.service.PollService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 투표 및 설문 API < API 48~52 > — 로그인 사용자, 마감은 작성자만 */
@RestController
@RequestMapping("/polls")
@RequiredArgsConstructor
public class PollController {

	private final PollService pollService;

	/** < API 48 > 목록 — tab: open(기본), closed, mine */
	@GetMapping
	public ApiResponse<PollListResponse> list(@CurrentUser AppUser me,
			@RequestParam(defaultValue = "open") @Pattern(regexp = "open|closed|mine") String tab) {
		return ApiResponse.ok(pollService.list(me, PollService.Tab.valueOf(tab.toUpperCase(Locale.ROOT))));
	}

	/** < API 49 > 상세와 결과 */
	@GetMapping("/{pollId}")
	public ApiResponse<PollDetailResponse> get(@CurrentUser AppUser me, @PathVariable @Positive Long pollId) {
		return ApiResponse.ok(pollService.get(me, pollId));
	}

	/** < API 50 > 만들기 → { pollId } */
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<Map<String, Long>> create(@CurrentUser AppUser me, @Valid @RequestBody PollCreateRequest request) {
		return ApiResponse.ok(pollService.create(me, request), "투표를 만들었어요.");
	}

	/** < API 51 > 투표하기 → 상세 */
	@PostMapping("/{pollId}/vote")
	public ApiResponse<PollDetailResponse> vote(@CurrentUser AppUser me, @PathVariable @Positive Long pollId,
			@Valid @RequestBody PollVoteRequest request) {
		return ApiResponse.ok(pollService.vote(me, pollId, request), "투표했어요.");
	}

	/** < API 52 > 지금 마감 (작성자만) → 상세 */
	@PostMapping("/{pollId}/close")
	public ApiResponse<PollDetailResponse> close(@CurrentUser AppUser me, @PathVariable @Positive Long pollId) {
		return ApiResponse.ok(pollService.close(me, pollId), "투표를 마감했어요.");
	}

	// === [FEAT crud] owner:P3 | START ===
	/** 투표 수정 (작성자만, 마감 전에만) — 제목, 마감 시각 → 상세 */
	@PatchMapping("/{pollId}")
	public ApiResponse<PollDetailResponse> update(@CurrentUser AppUser me, @PathVariable @Positive Long pollId,
			@Valid @RequestBody PollUpdateRequest request) {
		return ApiResponse.ok(pollService.update(me, pollId, request), "투표를 수정했어요.");
	}

	/** 투표 삭제 (작성자만) */
	@DeleteMapping("/{pollId}")
	public ApiResponse<Void> delete(@CurrentUser AppUser me, @PathVariable @Positive Long pollId) {
		pollService.delete(me, pollId);
		return ApiResponse.ok("투표를 삭제했어요.");
	}
	// === [FEAT crud] END ===
}
