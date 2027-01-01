// 소유: P2
package com.rookies6.DoQFlowAI.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.rookies6.DoQFlowAI.dto.request.BoardCommentUpdateRequest;
import com.rookies6.DoQFlowAI.dto.request.BoardPostCreateRequest;
import com.rookies6.DoQFlowAI.dto.request.BoardPostUpdateRequest;
import com.rookies6.DoQFlowAI.dto.response.BoardAttachmentResponse;
import com.rookies6.DoQFlowAI.dto.response.BoardCommentResponse;
import com.rookies6.DoQFlowAI.dto.response.BoardPostDetailResponse;
import com.rookies6.DoQFlowAI.dto.response.BoardPostSummaryResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.BoardAttachment;
import com.rookies6.DoQFlowAI.entity.BoardCategory;
import com.rookies6.DoQFlowAI.entity.BoardComment;
import com.rookies6.DoQFlowAI.entity.BoardPost;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.AppUserRepository;
import com.rookies6.DoQFlowAI.repository.BoardAttachmentRepository;
import com.rookies6.DoQFlowAI.repository.BoardCommentRepository;
import com.rookies6.DoQFlowAI.repository.BoardPostRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.multipart.MultipartFile;

/** 게시판 서비스 단위 테스트 < API 66~75 > — 토글 OFF 기준 */
class BoardServiceTest {

	private BoardPostRepository posts;
	private BoardCommentRepository comments;
	private BoardAttachmentRepository attachments;
	private AppUserRepository users;
	private VulnToggle vulnToggle;
	private BoardService service;
	private AppUser staff;
	private AppUser leader;
	private AppUser other;

	@TempDir
	Path uploadDir;

	@BeforeEach
	void setUp() {
		posts = mock(BoardPostRepository.class);
		comments = mock(BoardCommentRepository.class);
		attachments = mock(BoardAttachmentRepository.class);
		users = mock(AppUserRepository.class);
		vulnToggle = mock(VulnToggle.class);
		service = new BoardService(posts, comments, attachments, users, mock(AuditService.class),
				mock(BoardPostNativeSearch.class), vulnToggle);
		ReflectionTestUtils.setField(service, "uploadDir", uploadDir.toString());

		staff = user(1L, "staff", 1);
		leader = user(2L, "leader", 2);
		other = user(3L, "other", 1);
	}

	private AppUser user(long id, String principal, int rankLevel) {
		AppUser u = AppUser.builder().email(principal + "@example.com").passwordHash("FAKE-LAB-HASH")
				.name(principal).rankLevel(rankLevel).build();
		ReflectionTestUtils.setField(u, "id", id);
		when(users.findByPublicId(principal)).thenReturn(Optional.of(u));
		return u;
	}

	private BoardPost post(long id, BoardCategory category, AppUser author) {
		BoardPost p = BoardPost.builder().category(category).author(author).title("제목").content("본문").build();
		ReflectionTestUtils.setField(p, "id", id);
		when(posts.findById(id)).thenReturn(Optional.of(p));
		return p;
	}

	private static void assertError(ThrowingCallable call, ErrorCode code) {
		assertThatThrownBy(call)
				.isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).getErrorCode())
				.isEqualTo(code);
	}

	private static MockMultipartFile file(String name) {
		return new MockMultipartFile("files", name, "text/plain", "data".getBytes());
	}

	@Test
	void getPosts_invalidCategory_400() {
		assertError(() -> service.getPosts("free", null, "createdAt,desc", 0, 10, "staff"), ErrorCode.VALIDATION_ERROR);
		verify(posts, never()).search(any(), any(), any());
	}

	@Test
	void getPosts_sortNotInWhitelist_400() {
		assertError(() -> service.getPosts("qna", null, "id,desc", 0, 10, "staff"), ErrorCode.VALIDATION_ERROR);
		assertError(() -> service.getPosts("qna", null, "latest", 0, 10, "staff"), ErrorCode.VALIDATION_ERROR);
	}

	@Test
	void getPosts_pageOrSizeOutOfRange_400() {
		assertError(() -> service.getPosts("qna", null, "createdAt,desc", 0, 51, "staff"), ErrorCode.VALIDATION_ERROR);
		assertError(() -> service.getPosts("qna", null, "createdAt,desc", 0, 0, "staff"), ErrorCode.VALIDATION_ERROR);
		assertError(() -> service.getPosts("qna", null, "createdAt,desc", -1, 10, "staff"), ErrorCode.VALIDATION_ERROR);
	}

	@Test
	void getPosts_rejectsKeywordOver50Characters() {
		assertError(() -> service.getPosts("qna", "a".repeat(51), "createdAt,desc", 0, 10, "staff"), ErrorCode.VALIDATION_ERROR);
	}

	@Test
	void getPosts_usesBoundQueryAndRepositoryTotal() {
		BoardPost p = post(5L, BoardCategory.QNA, staff);
		Page<BoardPost> page = new PageImpl<>(List.of(p), PageRequest.of(1, 10), 11);
		when(posts.search(eq(BoardCategory.QNA), eq("hello"), any(Pageable.class))).thenReturn(page);
		when(comments.countByPostId(5L)).thenReturn(2L);

		Page<BoardPostSummaryResponse> result = service.getPosts("qna", "  hello  ", "title,asc", 1, 10, "staff");

		assertThat(result.getTotalElements()).isEqualTo(11);
		assertThat(result.getContent()).hasSize(1);
		BoardPostSummaryResponse item = result.getContent().get(0);
		assertThat(item.postId()).isEqualTo(5L);
		assertThat(item.category()).isEqualTo("qna");
		assertThat(item.authorName()).isEqualTo("staff");
		assertThat(item.commentCount()).isEqualTo(2);
		assertThat(item.authorEmail()).isNull();
	}

	// === [FEAT crud] owner:P3 | START ===
	@Test
	void getPosts_includesUpdatedAt_differsOnlyWhenEdited() {
		java.time.LocalDateTime created = java.time.LocalDateTime.of(2026, 12, 7, 14, 32);
		BoardPost edited = post(5L, BoardCategory.QNA, staff);
		BoardPost untouched = post(6L, BoardCategory.QNA, staff);
		ReflectionTestUtils.setField(edited, "createdAt", created);
		ReflectionTestUtils.setField(edited, "updatedAt", created.plusDays(1));
		ReflectionTestUtils.setField(untouched, "createdAt", created);
		ReflectionTestUtils.setField(untouched, "updatedAt", created);
		when(posts.search(eq(BoardCategory.QNA), isNull(), any(Pageable.class)))
				.thenReturn(new PageImpl<>(List.of(edited, untouched), PageRequest.of(0, 10), 2));

		List<BoardPostSummaryResponse> items = service.getPosts("qna", null, "createdAt,desc", 0, 10, "staff").getContent();

		assertThat(items.get(0).updatedAt()).isAfter(items.get(0).createdAt());
		assertThat(items.get(1).updatedAt()).isEqualTo(items.get(1).createdAt());
	}
	// === [FEAT crud] END ===

	@Test
	void getPosts_blankKeyword_passesNull() {
		when(posts.search(eq(BoardCategory.NOTICE), isNull(), any(Pageable.class)))
				.thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

		Page<BoardPostSummaryResponse> result = service.getPosts("notice", "   ", "createdAt,desc", 0, 10, "staff");

		assertThat(result.getTotalElements()).isZero();
		verify(posts).search(eq(BoardCategory.NOTICE), isNull(), any(Pageable.class));
	}

	@Test
	void getPost_hidesAuthorEmail() {
		post(5L, BoardCategory.QNA, staff);

		BoardPostDetailResponse detail = service.getPost(5L, "other");

		assertThat(detail.postId()).isEqualTo(5L);
		assertThat(detail.body()).isEqualTo("본문");
		assertThat(detail.mine()).isFalse();
		assertThat(detail.authorEmail()).isNull();
	}

	@Test
	void createPost_noticeByStaff_403() {
		assertError(() -> service.createPost("notice", new BoardPostCreateRequest("공지", "본문"), "staff"),
				ErrorCode.FORBIDDEN);
	}

	@Test
	void createPost_noticeByLeader_returnsPostId() {
		when(posts.save(any(BoardPost.class))).thenAnswer(inv -> {
			BoardPost saved = inv.getArgument(0);
			ReflectionTestUtils.setField(saved, "id", 9L);
			return saved;
		});

		BoardPostDetailResponse detail = service.createPost("notice", new BoardPostCreateRequest(" 공지 ", "본문"), "leader");

		assertThat(detail.postId()).isEqualTo(9L);
		assertThat(detail.title()).isEqualTo("공지");
		assertThat(detail.mine()).isTrue();
	}

	// === [FEAT rank3] owner:P3 | START ===
	@Test
	void createPost_noticeByAdmin_allowed() {
		user(4L, "admin", 3);
		when(posts.save(any(BoardPost.class))).thenAnswer(inv -> inv.getArgument(0));

		BoardPostDetailResponse detail = service.createPost("notice", new BoardPostCreateRequest("공지", "본문"), "admin");

		assertThat(detail.title()).isEqualTo("공지");
	}
	// === [FEAT rank3] END ===

	@Test
	void createPost_withoutLogin_401() {
		assertError(() -> service.createPost("qna", new BoardPostCreateRequest("제목", "본문"), null),
				ErrorCode.UNAUTHORIZED);
	}

	@Test
	void updatePost_emptyRequest_400() {
		post(5L, BoardCategory.QNA, staff);

		assertError(() -> service.updatePost(5L, new BoardPostUpdateRequest(null, null), "staff"),
				ErrorCode.VALIDATION_ERROR);
		assertError(() -> service.updatePost(5L, new BoardPostUpdateRequest("  ", null), "staff"),
				ErrorCode.VALIDATION_ERROR);
	}

	@Test
	void updatePost_titleOnly_keepsBody() {
		post(5L, BoardCategory.QNA, staff);

		BoardPostDetailResponse detail = service.updatePost(5L, new BoardPostUpdateRequest("새 제목", null), "staff");

		assertThat(detail.title()).isEqualTo("새 제목");
		assertThat(detail.body()).isEqualTo("본문");
	}

	@Test
	void updateAndDeletePost_byOtherUser_404() {
		post(5L, BoardCategory.QNA, staff);

		assertError(() -> service.updatePost(5L, new BoardPostUpdateRequest("x", null), "other"), ErrorCode.NOT_FOUND);
		assertError(() -> service.deletePost(5L, "other"), ErrorCode.NOT_FOUND);
		verify(posts, never()).delete(any());
	}

	@Test
	void deleteComment_byOtherUser_404() {
		BoardPost p = post(5L, BoardCategory.QNA, staff);
		BoardComment c = BoardComment.builder().post(p).author(staff).body("댓글").build();
		ReflectionTestUtils.setField(c, "id", 7L);
		when(comments.findById(7L)).thenReturn(Optional.of(c));

		assertError(() -> service.deleteComment(7L, "other"), ErrorCode.NOT_FOUND);
		verify(comments, never()).delete(any());
	}

	// === [FEAT crud] owner:P3 | START ===
	private BoardComment comment(long id, AppUser author) {
		BoardPost p = post(5L, BoardCategory.QNA, author);
		BoardComment c = BoardComment.builder().post(p).author(author).body("원래 댓글").build();
		ReflectionTestUtils.setField(c, "id", id);
		when(comments.findById(id)).thenReturn(Optional.of(c));
		return c;
	}

	@Test
	void updateComment_byAuthor_changesBodyAndSetsUpdatedAt() {
		BoardComment c = comment(7L, staff);
		assertThat(c.getUpdatedAt()).isNull();

		BoardCommentResponse res = service.updateComment(7L, new BoardCommentUpdateRequest("고친 댓글"), "staff");

		assertThat(c.getBody()).isEqualTo("고친 댓글");
		assertThat(c.getUpdatedAt()).isNotNull();
		assertThat(res.updatedAt()).isNotNull();
	}

	@Test
	void updateComment_byOtherUser_404_andBodyUnchanged() {
		BoardComment c = comment(7L, staff);

		assertError(() -> service.updateComment(7L, new BoardCommentUpdateRequest("남이 고침"), "other"),
				ErrorCode.NOT_FOUND);
		assertThat(c.getBody()).isEqualTo("원래 댓글");
		assertThat(c.getUpdatedAt()).isNull();
	}

	@Test
	void updateComment_missingComment_404() {
		when(comments.findById(99L)).thenReturn(Optional.empty());
		assertError(() -> service.updateComment(99L, new BoardCommentUpdateRequest("x"), "staff"), ErrorCode.NOT_FOUND);
	}

	@Test
	void updateComment_vuln43On_otherUserCanEdit() {
		when(vulnToggle.on("4-3")).thenReturn(true);
		BoardComment c = comment(7L, staff);

		service.updateComment(7L, new BoardCommentUpdateRequest("남이 고침"), "other");

		assertThat(c.getBody()).isEqualTo("남이 고침");
	}
	// === [FEAT crud] END ===

	@Test
	void uploadAttachments_notArchive_400() {
		post(5L, BoardCategory.QNA, staff);

		assertError(() -> service.uploadAttachments(5L, List.of(file("a.md")), "staff"), ErrorCode.VALIDATION_ERROR);
	}

	@Test
	void uploadAttachments_byOtherUser_404() {
		post(5L, BoardCategory.ARCHIVE, staff);

		assertError(() -> service.uploadAttachments(5L, List.of(file("a.md")), "other"), ErrorCode.NOT_FOUND);
	}

	@Test
	void uploadAttachments_countLimits_400() {
		post(5L, BoardCategory.ARCHIVE, staff);
		List<MultipartFile> eleven = new ArrayList<>();
		for (int i = 0; i < 11; i++) {
			eleven.add(file("f" + i + ".txt"));
		}
		assertError(() -> service.uploadAttachments(5L, eleven, "staff"), ErrorCode.VALIDATION_ERROR);

		when(attachments.countByPostId(5L)).thenReturn(8L);
		assertError(() -> service.uploadAttachments(5L, List.of(file("a.txt"), file("b.txt"), file("c.txt")), "staff"),
				ErrorCode.VALIDATION_ERROR);
	}

	@Test
	void uploadAttachments_disallowedExtension_400_andNothingWritten() throws IOException {
		post(5L, BoardCategory.ARCHIVE, staff);

		assertError(() -> service.uploadAttachments(5L, List.of(file("ok.md"), file("image.png")), "staff"),
				ErrorCode.VALIDATION_ERROR);
		try (Stream<Path> stored = Files.list(uploadDir)) {
			assertThat(stored).isEmpty();
		}
	}

	@Test
	void uploadAttachments_traversalName_storedAsUuid() throws IOException {
		post(5L, BoardCategory.ARCHIVE, staff);
		when(attachments.save(any(BoardAttachment.class))).thenAnswer(inv -> inv.getArgument(0));

		List<BoardAttachmentResponse> result =
				service.uploadAttachments(5L, List.of(file("../../evil.md")), "staff");

		assertThat(result).hasSize(1);
		assertThat(result.get(0).originalName()).isEqualTo("evil.md");
		try (Stream<Path> stored = Files.list(uploadDir)) {
			assertThat(stored).hasSize(1).allMatch(path -> path.getFileName().toString().endsWith(".md"));
		}
	}
	// === [FEAT admin-content] owner:P3 | START ===

	@Test
	void admin_canUpdateAndDeleteOthersPostAndComment() {
		AppUser admin = user(9L, "admin", 3);
		BoardPost p = post(5L, BoardCategory.QNA, staff);
		BoardComment c = BoardComment.builder().post(p).author(staff).body("댓글").build();
		ReflectionTestUtils.setField(c, "id", 7L);
		when(comments.findById(7L)).thenReturn(Optional.of(c));

		service.updateComment(7L, new BoardCommentUpdateRequest("관리자 수정"), "admin");
		service.deleteComment(7L, "admin");
		service.deletePost(5L, "admin");

		assertThat(c.getBody()).isEqualTo("관리자 수정");
		verify(comments).delete(c);
		verify(posts).delete(p);
		assertThat(admin.isAdmin()).isTrue();
	}

	@Test
	void leader_stillCannotDeleteOthersPost() {
		post(5L, BoardCategory.QNA, staff);
		assertError(() -> service.deletePost(5L, "leader"), ErrorCode.NOT_FOUND);
		verify(posts, never()).delete(any());
	}
	// === [FEAT admin-content] END ===
}
