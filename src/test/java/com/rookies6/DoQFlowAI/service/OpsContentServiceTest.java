// === [FEAT cms] owner:P3 | START ===
package com.rookies6.DoQFlowAI.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.rookies6.DoQFlowAI.dto.request.BoardPostCreateRequest;
import com.rookies6.DoQFlowAI.dto.response.OpsContentResponse;
import com.rookies6.DoQFlowAI.dto.response.PageResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.AuditEventType;
import com.rookies6.DoQFlowAI.entity.AuditResult;
import com.rookies6.DoQFlowAI.entity.BoardCategory;
import com.rookies6.DoQFlowAI.entity.BoardComment;
import com.rookies6.DoQFlowAI.entity.BoardPost;
import com.rookies6.DoQFlowAI.entity.Poll;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.BoardCommentRepository;
import com.rookies6.DoQFlowAI.repository.BoardPostRepository;
import com.rookies6.DoQFlowAI.repository.CalendarEventRepository;
import com.rookies6.DoQFlowAI.repository.DocumentCommentRepository;
import com.rookies6.DoQFlowAI.repository.OpsContentRepository;
import com.rookies6.DoQFlowAI.repository.PollRepository;
import java.util.List;
import java.util.Optional;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.test.util.ReflectionTestUtils;

/** 운영 관리 > 콘텐츠 관리 서비스 단위 테스트 (PUSHME.md 2차 확장 6-2) */
class OpsContentServiceTest {

	private OpsContentRepository opsContents;
	private BoardPostRepository posts;
	private BoardCommentRepository boardComments;
	private DocumentCommentRepository documentComments;
	private PollRepository polls;
	private CalendarEventRepository events;
	private BoardService boardService;
	private AuditService audit;
	private VulnToggle vulnToggle;
	private OpsContentService service;

	private AppUser admin;
	private AppUser staff;
	private AppUser leader;

	@BeforeEach
	void setUp() {
		opsContents = mock(OpsContentRepository.class);
		posts = mock(BoardPostRepository.class);
		boardComments = mock(BoardCommentRepository.class);
		documentComments = mock(DocumentCommentRepository.class);
		polls = mock(PollRepository.class);
		events = mock(CalendarEventRepository.class);
		boardService = mock(BoardService.class);
		audit = mock(AuditService.class);
		vulnToggle = mock(VulnToggle.class);
		service = new OpsContentService(opsContents, posts, boardComments, documentComments, polls, events,
				boardService, new AdminGuard(), audit, vulnToggle);

		admin = user(9L, "admin@pushme.md", 3);
		staff = user(1L, "staff@example.com", 1);
		leader = user(2L, "leader@example.com", 2);
	}

	private static AppUser user(long id, String email, int rankLevel) {
		AppUser u = AppUser.builder().email(email).passwordHash("FAKE-LAB-HASH").name(email.substring(0, 3))
				.rankLevel(rankLevel).build();
		ReflectionTestUtils.setField(u, "id", id);
		return u;
	}

	private BoardPost post(long id, AppUser author) {
		BoardPost p = BoardPost.builder().category(BoardCategory.NOTICE).author(author).title("공지 제목")
				.content("공지 본문").build();
		ReflectionTestUtils.setField(p, "id", id);
		return p;
	}

	private static void assertError(ThrowingCallable call, ErrorCode code) {
		assertThatThrownBy(call)
				.isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).getErrorCode())
				.isEqualTo(code);
	}

	// ---------------------------------------------------------------- 권한 (🟢 OFF)

	@Test
	void staffAndLeader_forbidden_onEveryMethod() {
		for (AppUser me : new AppUser[] {staff, leader}) {
			assertError(() -> service.list(me, "posts", null, 0, 20), ErrorCode.FORBIDDEN);
			assertError(() -> service.delete(me, "posts", 5L), ErrorCode.FORBIDDEN);
			assertError(() -> service.createPost(me, "notice", new BoardPostCreateRequest("t", "b")),
					ErrorCode.FORBIDDEN);
		}
		verifyNoInteractions(opsContents, posts, boardService, audit);
	}

	// ---------------------------------------------------------------- 목록

	@Test
	void list_posts_hasTypeFieldsAndCommentCount() {
		when(opsContents.searchPosts(isNull(), any())).thenReturn(new PageImpl<>(List.of(post(5L, staff))));
		when(opsContents.countCommentsByPost(any())).thenReturn(List.<Object[]>of(new Object[] {5L, 3L}));

		PageResponse<?> res = service.list(admin, "posts", "   ", 0, 20);

		OpsContentResponse.Post item = (OpsContentResponse.Post) res.content().get(0);
		assertThat(item.id()).isEqualTo(5L);
		assertThat(item.category()).isEqualTo("NOTICE");
		assertThat(item.title()).isEqualTo("공지 제목");
		assertThat(item.authorName()).isEqualTo("sta");
		assertThat(item.commentCount()).isEqualTo(3L);
	}

	@Test
	void list_boardComments_trimsKeyword_fullBodyAndPostCategory() {
		BoardComment c = BoardComment.builder().post(post(5L, staff)).author(staff).body("x".repeat(150)).build();
		ReflectionTestUtils.setField(c, "id", 7L);
		when(opsContents.searchBoardComments(eq("욕설"), any())).thenReturn(new PageImpl<>(List.of(c)));

		OpsContentResponse.BoardCommentItem item =
				(OpsContentResponse.BoardCommentItem) service.list(admin, "board-comments", "  욕설 ", 0, 20).content().get(0);

		assertThat(item.postId()).isEqualTo(5L);
		assertThat(item.category()).isEqualTo("NOTICE");
		assertThat(item.body()).hasSize(150);
	}

	@Test
	void list_polls_hasClosedAndVoterCount() {
		Poll poll = Poll.of(leader, "점심", java.time.LocalDateTime.now().minusDays(1));
		ReflectionTestUtils.setField(poll, "id", 3L);
		when(opsContents.searchPolls(any(), any())).thenReturn(new PageImpl<>(List.of(poll)));
		when(opsContents.countVotersByPoll(any())).thenReturn(List.<Object[]>of(new Object[] {3L, 4L}));

		OpsContentResponse.PollItem item = (OpsContentResponse.PollItem) service.list(admin, "polls", null, 0, 20)
				.content().get(0);

		assertThat(item.closed()).isTrue();
		assertThat(item.voterCount()).isEqualTo(4L);
		assertThat(item.authorName()).isEqualTo("lea");
	}

	@Test
	void list_emptyPage_skipsCountQuery() {
		when(opsContents.searchPosts(any(), any())).thenReturn(new PageImpl<>(List.of()));

		assertThat(service.list(admin, "posts", null, 0, 20).content()).isEmpty();
		verify(opsContents, never()).countCommentsByPost(any());
	}

	@Test
	void list_unknownType_400() {
		assertError(() -> service.list(admin, "messages", null, 0, 20), ErrorCode.VALIDATION_ERROR);
	}

	// ---------------------------------------------------------------- 삭제

	@Test
	void delete_othersPost_byAdmin_deletesAndAuditsOriginalAuthor() {
		BoardPost p = post(5L, staff);
		when(posts.findById(5L)).thenReturn(Optional.of(p));

		service.delete(admin, "posts", 5L);

		verify(posts).delete(p);
		verify(audit).log(eq(AuditEventType.OPS_CONTENT_DELETE), eq(AuditResult.SUCCESS), eq(9L),
				eq("BOARD_POST"), eq(5L), eq("type=posts, authorId=1"));
	}

	@Test
	void delete_poll_byAdmin() {
		Poll poll = mock(Poll.class);
		when(poll.getAuthor()).thenReturn(leader);
		when(polls.findById(3L)).thenReturn(Optional.of(poll));

		service.delete(admin, "polls", 3L);

		verify(polls).delete(poll);
	}

	@Test
	void delete_missing_404_andNoAudit() {
		when(boardComments.findById(99L)).thenReturn(Optional.empty());

		assertError(() -> service.delete(admin, "board-comments", 99L), ErrorCode.NOT_FOUND);
		verify(boardComments, never()).delete(any());
		verifyNoInteractions(audit);
	}

	// ---------------------------------------------------------------- 작성

	@Test
	void createPost_byAdmin_delegatesToBoardServiceWithAdminPublicId() {
		BoardPostCreateRequest req = new BoardPostCreateRequest("공지", "본문");

		service.createPost(admin, "notice", req);

		verify(boardService).createPost("notice", req, admin.getPublicId());
	}

	// ---------------------------------------------------------------- 🔴 3-4 ON

	@Test
	void vuln34On_staffCanListAndDelete() {
		when(vulnToggle.on("3-4")).thenReturn(true);
		when(opsContents.searchPosts(any(), any())).thenReturn(new PageImpl<>(List.of()));
		BoardPost p = post(5L, leader);
		when(posts.findById(5L)).thenReturn(Optional.of(p));

		service.list(staff, "posts", null, 0, 20);
		service.delete(staff, "posts", 5L);

		verify(posts).delete(p);
		verify(audit).log(eq(AuditEventType.OPS_CONTENT_DELETE), any(), eq(1L), anyString(), eq(5L), anyString());
	}
}
// === [FEAT cms] END ===
