// 소유: P2
package com.rookies6.DoQFlowAI.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.multipart.MultipartFile;

@ExtendWith(MockitoExtension.class)
class BoardControllerTest {

	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 12, 0);

	@Mock
	private BoardService boardService;

	@InjectMocks
	private BoardController boardController;

	@Test
	void getPosts_returnsPagedResponse() {
		BoardPostSummaryResponse summary = new BoardPostSummaryResponse(
				1L, "notice", "공지 제목", "홍길동", 2, 2, 0, NOW, null);
		var page = new PageImpl<>(List.of(summary), PageRequest.of(0, 10), 1);
		when(boardService.getPosts("notice", null, "createdAt,desc", 0, 10, null)).thenReturn(page);

		ApiResponse<PageResponse<BoardPostSummaryResponse>> response =
				boardController.getPosts("notice", null, "createdAt,desc", 0, 10, null);

		assertThat(response.success()).isTrue();
		assertThat(response.data().totalElements()).isEqualTo(1);
		assertThat(response.data().content().get(0).postId()).isEqualTo(1L);
		assertThat(response.data().content().get(0).authorName()).isEqualTo("홍길동");
		verify(boardService).getPosts(eq("notice"), isNull(), eq("createdAt,desc"), eq(0), eq(10), isNull());
	}

	@Test
	void createPost_returnsDetailWithPostId() {
		var auth = new UsernamePasswordAuthenticationToken("user-uuid", null, List.of());
		var req = new BoardPostCreateRequest("새 글", "본문 내용");
		var detail = new BoardPostDetailResponse(
				1L, "qna", "새 글", "본문 내용", "이승혁", 1, true, NOW, NOW, List.of(), null);
		when(boardService.createPost(eq("qna"), any(BoardPostCreateRequest.class), eq("user-uuid")))
				.thenReturn(detail);

		ApiResponse<BoardPostDetailResponse> response = boardController.createPost("qna", req, auth);

		assertThat(response.success()).isTrue();
		assertThat(response.data().postId()).isEqualTo(1L);
		assertThat(response.data().body()).isEqualTo("본문 내용");
		assertThat(response.data().mine()).isTrue();
	}

	@Test
	void updateAndDeletePost_callsService() {
		var auth = new UsernamePasswordAuthenticationToken("user-uuid", null, List.of());
		var updateReq = new BoardPostUpdateRequest("수정 제목", null);
		var updated = new BoardPostDetailResponse(
				1L, "qna", "수정 제목", "기존 본문", "이승혁", 1, true, NOW, NOW, List.of(), null);
		when(boardService.updatePost(1L, updateReq, "user-uuid")).thenReturn(updated);

		ApiResponse<BoardPostDetailResponse> updateRes = boardController.updatePost(1L, updateReq, auth);
		ApiResponse<Void> deleteRes = boardController.deletePost(1L, auth);

		assertThat(updateRes.data().title()).isEqualTo("수정 제목");
		assertThat(deleteRes.success()).isTrue();
		verify(boardService).deletePost(1L, "user-uuid");
	}

	@Test
	void commentEndpoints_workAsExpected() {
		var auth = new UsernamePasswordAuthenticationToken("user-uuid", null, List.of());
		var comment = new BoardCommentResponse(5L, "댓글입니다", "이승혁", 1, true, NOW, null);
		when(boardService.getComments(1L, "user-uuid")).thenReturn(List.of(comment));
		when(boardService.createComment(1L, new BoardCommentCreateRequest("댓글입니다"), "user-uuid"))
				.thenReturn(comment);

		ApiResponse<List<BoardCommentResponse>> listRes = boardController.getComments(1L, auth);
		ApiResponse<BoardCommentResponse> createRes =
				boardController.createComment(1L, new BoardCommentCreateRequest("댓글입니다"), auth);
		ApiResponse<Void> deleteRes = boardController.deleteComment(5L, auth);

		assertThat(listRes.data()).hasSize(1);
		assertThat(createRes.data().commentId()).isEqualTo(5L);
		assertThat(deleteRes.success()).isTrue();
		verify(boardService).deleteComment(5L, "user-uuid");
	}

	@Test
	void uploadAttachments_passesFileList() {
		var auth = new UsernamePasswordAuthenticationToken("user-uuid", null, List.of());
		List<MultipartFile> files = List.of(
				new MockMultipartFile("files", "a.md", "text/markdown", "# a".getBytes()),
				new MockMultipartFile("files", "b.txt", "text/plain", "b".getBytes()));
		when(boardService.uploadAttachments(eq(1L), anyList(), eq("user-uuid")))
				.thenReturn(List.of(
						new BoardAttachmentResponse(10L, "a.md", 3),
						new BoardAttachmentResponse(11L, "b.txt", 1)));

		ApiResponse<List<BoardAttachmentResponse>> response = boardController.uploadAttachments(1L, files, auth);

		assertThat(response.data()).extracting(BoardAttachmentResponse::originalName)
				.containsExactly("a.md", "b.txt");
	}
}
