// 소유: P4 현준
package com.rookies6.DoQFlowAI.controller;

import com.rookies6.DoQFlowAI.dto.request.MessageSendRequest;
import com.rookies6.DoQFlowAI.dto.response.ApiResponse;
import com.rookies6.DoQFlowAI.dto.response.MessageListResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.security.CurrentUser;
import com.rookies6.DoQFlowAI.service.MessageService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 쪽지 API < API 43~47 > — 로그인 사용자. 사용자 ID 는 요청으로 받지 않는다(본인 기준) */
@RestController
@RequestMapping("/messages")
@RequiredArgsConstructor
public class MessageController {

	private final MessageService messageService;

	/** < API 43 > 받은 쪽지함 */
	@GetMapping("/inbox")
	public ApiResponse<MessageListResponse> inbox(@CurrentUser AppUser me) {
		return ApiResponse.ok(messageService.inbox(me));
	}

	/** < API 44 > 보낸 쪽지함 */
	@GetMapping("/sent")
	public ApiResponse<MessageListResponse> sent(@CurrentUser AppUser me) {
		return ApiResponse.ok(messageService.sent(me));
	}

	/** < API 45 > 단건 보기 — 받은 사람이 열면 읽음 처리 */
	@GetMapping("/{messageId}")
	public ApiResponse<?> get(@CurrentUser AppUser me, @PathVariable @Positive Long messageId) {
		return ApiResponse.ok(messageService.get(me, messageId));
	}

	/** < API 46 > 보내기 — { receiverEmail, body } → { messageId } */
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<Map<String, Long>> send(@CurrentUser AppUser me, @Valid @RequestBody MessageSendRequest request) {
		return ApiResponse.ok(messageService.send(me, request), "쪽지를 보냈어요.");
	}

	/** < API 47 > 삭제 — 내 쪽지함에서만 */
	@DeleteMapping("/{messageId}")
	public ApiResponse<Void> delete(@CurrentUser AppUser me, @PathVariable @Positive Long messageId) {
		messageService.delete(me, messageId);
		return ApiResponse.ok("쪽지를 삭제했어요.");
	}
}
