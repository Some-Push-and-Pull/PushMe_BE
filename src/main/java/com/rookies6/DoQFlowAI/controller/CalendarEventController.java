// 소유: P2
package com.rookies6.DoQFlowAI.controller;

import com.rookies6.DoQFlowAI.dto.request.CalendarEventCreateRequest;
import com.rookies6.DoQFlowAI.dto.response.ApiResponse;
import com.rookies6.DoQFlowAI.dto.response.CalendarEventResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.security.CurrentUser;
import com.rookies6.DoQFlowAI.service.CalendarEventService;
import java.util.List;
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

/** 캘린더 < API 78~82 > — 로그인 사용자. 등록자(ownerId)는 요청으로 받지 않는다 */
@RestController
@RequestMapping("/calendar/events")
@RequiredArgsConstructor
public class CalendarEventController {

	private final CalendarEventService calendarService;

	/** < API 78 > 기간 조회 — from, to는 yyyy-MM-dd, 최대 62일. 내 일정 + 팀 공개 일정 */
	@GetMapping
	public ApiResponse<List<CalendarEventResponse>> list(
			@CurrentUser AppUser me,
			@RequestParam(required = false) String from,
			@RequestParam(required = false) String to,
			@RequestParam(required = false) Long ownerId) {
		return ApiResponse.ok(calendarService.list(me, from, to, ownerId));
	}

	/** < API 79 > 일정 상세 — 볼 수 없는 일정은 404 */
	@GetMapping("/{eventId}")
	public ApiResponse<CalendarEventResponse> get(@CurrentUser AppUser me, @PathVariable Long eventId) {
		return ApiResponse.ok(calendarService.get(me, eventId));
	}

	/** < API 80 > 일정 등록 — { title, startAt, endAt, visibility, documentId? }. 201 */
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<CalendarEventResponse> create(
			@CurrentUser AppUser me,
			@RequestBody CalendarEventCreateRequest request) {
		return ApiResponse.ok(calendarService.create(me, request));
	}

	/** < API 81 > 일정 수정 — 바뀐 필드만, 등록자만(아니면 404) */
	@PatchMapping("/{eventId}")
	public ApiResponse<CalendarEventResponse> update(
			@CurrentUser AppUser me,
			@PathVariable Long eventId,
			@RequestBody Map<String, Object> patch) {
		return ApiResponse.ok(calendarService.update(me, eventId, patch));
	}

	/** < API 82 > 일정 삭제 — 등록자만(아니면 404). 204 */
	@DeleteMapping("/{eventId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@CurrentUser AppUser me, @PathVariable Long eventId) {
		calendarService.delete(me, eventId);
	}
}
