// 소유: P2
package com.rookies6.DoQFlowAI.controller;

import com.rookies6.DoQFlowAI.dto.request.DocumentCommentCreateRequest;
import com.rookies6.DoQFlowAI.dto.request.DocumentCommentUpdateRequest;
import com.rookies6.DoQFlowAI.dto.response.ApiResponse;
import com.rookies6.DoQFlowAI.dto.response.DocumentCommentResponse;
import com.rookies6.DoQFlowAI.dto.response.MentionCandidateResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.security.CurrentUser;
import com.rookies6.DoQFlowAI.service.DocumentCommentService;
import jakarta.validation.Valid;
import java.util.List;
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

/** 문서 댓글과 멘션 < API 53~56 > — 그 문서를 볼 수 있는 사람만, 권한 밖은 404 */
@RestController
@RequestMapping("/documents/{documentId}")
@RequiredArgsConstructor
public class DocumentCommentController {

	private final DocumentCommentService commentService;

	/** < API 53 > 문서 댓글 목록 */
	@GetMapping("/comments")
	public ApiResponse<List<DocumentCommentResponse>> list(@CurrentUser AppUser me, @PathVariable Long documentId) {
		return ApiResponse.ok(commentService.list(me, documentId));
	}

	/** < API 54 > 댓글 작성 — { body, mentionUuids } */
	@PostMapping("/comments")
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<DocumentCommentResponse> create(
			@CurrentUser AppUser me,
			@PathVariable Long documentId,
			@Valid @RequestBody DocumentCommentCreateRequest request) {
		return ApiResponse.ok(commentService.create(me, documentId, request));
	}

	/** < API 55 > 댓글 삭제 — 작성자만, 아니면 404. 204 */
	@DeleteMapping("/comments/{commentId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@CurrentUser AppUser me, @PathVariable Long documentId, @PathVariable Long commentId) {
		commentService.delete(me, documentId, commentId);
	}

	// === [FEAT crud] owner:P3 | START ===
	/** 댓글 수정 — 작성자만(4-3 ON이면 남의 댓글도), 아니면 404. { body } → 수정된 댓글 */
	@PatchMapping("/comments/{commentId}")
	public ApiResponse<DocumentCommentResponse> update(
			@CurrentUser AppUser me,
			@PathVariable Long documentId,
			@PathVariable Long commentId,
			@Valid @RequestBody DocumentCommentUpdateRequest request) {
		return ApiResponse.ok(commentService.update(me, documentId, commentId, request));
	}
	// === [FEAT crud] END ===

	/** < API 56 > 멘션 후보 — 등록자와 수락한 열람자 중 나를 뺀 최대 10명 */
	@GetMapping("/mention-candidates")
	public ApiResponse<List<MentionCandidateResponse>> mentionCandidates(
			@CurrentUser AppUser me,
			@PathVariable Long documentId,
			@RequestParam(required = false) String q) {
		return ApiResponse.ok(commentService.mentionCandidates(me, documentId, q));
	}
}
