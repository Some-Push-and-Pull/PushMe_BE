// 소유: P2
package com.rookies6.DoQFlowAI.controller;

import com.rookies6.DoQFlowAI.dto.request.BoardCommentCreateRequest;
import com.rookies6.DoQFlowAI.dto.request.BoardPostCreateRequest;
import com.rookies6.DoQFlowAI.dto.request.BoardPostUpdateRequest;
import com.rookies6.DoQFlowAI.dto.response.ApiResponse;
import com.rookies6.DoQFlowAI.dto.response.BoardAttachmentResponse;
import com.rookies6.DoQFlowAI.dto.response.BoardCommentResponse;
import com.rookies6.DoQFlowAI.dto.response.BoardPostDetailResponse;
import com.rookies6.DoQFlowAI.dto.response.BoardPostSummaryResponse;
import com.rookies6.DoQFlowAI.dto.response.PageResponse;
import com.rookies6.DoQFlowAI.service.BoardService;
import com.rookies6.DoQFlowAI.service.BoardService.AttachmentDownloadPayload;
import jakarta.validation.Valid;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/board")
@RequiredArgsConstructor
public class BoardController {

	private final BoardService boardService;

	// < API 66 > 카테고리별 게시글 목록 조회
	@GetMapping("/{category}/posts")
	public ApiResponse<PageResponse<BoardPostSummaryResponse>> getPosts(
			@PathVariable String category,
			@RequestParam(required = false) String keyword,
			@RequestParam(defaultValue = "latest") String sort,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size,
			Authentication authentication) {
		var resultPage = boardService.getPosts(
				category,
				keyword,
				sort,
				page,
				size,
				authentication != null ? authentication.getName() : null
		);
		return ApiResponse.ok(PageResponse.of(resultPage, item -> item));
	}

	// < API 67 > 게시글 상세 조회
	@GetMapping("/posts/{id}")
	public ApiResponse<BoardPostDetailResponse> getPost(
			@PathVariable Long id,
			Authentication authentication) {
		return ApiResponse.ok(boardService.getPost(
				id,
				authentication != null ? authentication.getName() : null
		));
	}

	// < API 68 > 카테고리별 게시글 작성 (공지사항은 팀장 직급만 허용)
	@PostMapping("/{category}/posts")
	public ApiResponse<BoardPostDetailResponse> createPost(
			@PathVariable String category,
			@Valid @RequestBody BoardPostCreateRequest request,
			Authentication authentication) {
		return ApiResponse.ok(boardService.createPost(
				category,
				request,
				authentication != null ? authentication.getName() : null
		));
	}

	// < API 69 > 게시글 수정 (작성자만 허용)
	@PatchMapping("/posts/{id}")
	public ApiResponse<BoardPostDetailResponse> updatePost(
			@PathVariable Long id,
			@Valid @RequestBody BoardPostUpdateRequest request,
			Authentication authentication) {
		return ApiResponse.ok(boardService.updatePost(
				id,
				request,
				authentication != null ? authentication.getName() : null
		));
	}

	// < API 70 > 게시글 삭제 (작성자만 허용)
	@DeleteMapping("/posts/{id}")
	public ApiResponse<Void> deletePost(
			@PathVariable Long id,
			Authentication authentication) {
		boardService.deletePost(
				id,
				authentication != null ? authentication.getName() : null
		);
		return ApiResponse.ok();
	}

	// < API 71 > 게시글 댓글 목록 조회
	@GetMapping("/posts/{id}/comments")
	public ApiResponse<List<BoardCommentResponse>> getComments(
			@PathVariable Long id,
			Authentication authentication) {
		return ApiResponse.ok(boardService.getComments(
				id,
				authentication != null ? authentication.getName() : null
		));
	}

	// < API 72 > 게시글 댓글 작성
	@PostMapping("/posts/{id}/comments")
	public ApiResponse<BoardCommentResponse> createComment(
			@PathVariable Long id,
			@Valid @RequestBody BoardCommentCreateRequest request,
			Authentication authentication) {
		return ApiResponse.ok(boardService.createComment(
				id,
				request,
				authentication != null ? authentication.getName() : null
		));
	}

	// < API 73 > 댓글 삭제 (작성자만 허용)
	@DeleteMapping("/comments/{id}")
	public ApiResponse<Void> deleteComment(
			@PathVariable Long id,
			Authentication authentication) {
		boardService.deleteComment(
				id,
				authentication != null ? authentication.getName() : null
		);
		return ApiResponse.ok();
	}

	// < API 74 > 자료실 게시글 첨부파일 업로드
	@PostMapping(value = "/posts/{id}/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ApiResponse<BoardAttachmentResponse> uploadAttachment(
			@PathVariable Long id,
			@RequestParam("file") MultipartFile file,
			Authentication authentication) {
		return ApiResponse.ok(boardService.uploadAttachment(
				id,
				file,
				authentication != null ? authentication.getName() : null
		));
	}

	// < API 75 > 첨부파일 다운로드
	@GetMapping("/attachments/{id}/download")
	public ResponseEntity<Resource> downloadAttachment(
			@PathVariable Long id,
			Authentication authentication) throws IOException {
		AttachmentDownloadPayload payload = boardService.downloadAttachment(
				id,
				authentication != null ? authentication.getName() : null
		);
		String encodedName = URLEncoder.encode(payload.originalFilename(), StandardCharsets.UTF_8)
				.replaceAll("\\+", "%20");
		ContentDisposition disposition = ContentDisposition.attachment()
				.filename(payload.originalFilename(), StandardCharsets.UTF_8)
				.build();

		MediaType mediaType = MediaType.APPLICATION_OCTET_STREAM;
		if (payload.mimeType() != null && !payload.mimeType().isBlank()) {
			try {
				mediaType = MediaType.parseMediaType(payload.mimeType());
			} catch (IllegalArgumentException ignored) {
				mediaType = MediaType.APPLICATION_OCTET_STREAM;
			}
		}

		return ResponseEntity.ok()
				.contentType(mediaType)
				.header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString() + "; filename*=UTF-8''" + encodedName)
				.body(payload.resource());
	}
}
