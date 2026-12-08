// === [FEAT cms] owner:P3 | START ===
package com.rookies6.DoQFlowAI.service;

import com.rookies6.DoQFlowAI.dto.request.BoardPostCreateRequest;
import com.rookies6.DoQFlowAI.dto.response.BoardPostDetailResponse;
import com.rookies6.DoQFlowAI.dto.response.OpsContentResponse;
import com.rookies6.DoQFlowAI.dto.response.PageResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.AuditEventType;
import com.rookies6.DoQFlowAI.entity.AuditResult;
import com.rookies6.DoQFlowAI.entity.BoardComment;
import com.rookies6.DoQFlowAI.entity.BoardPost;
import com.rookies6.DoQFlowAI.entity.CalendarEvent;
import com.rookies6.DoQFlowAI.entity.DocumentComment;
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
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 운영 관리 > 콘텐츠 관리 (PUSHME.md 2차 확장 6-2) — 관리자 전용
 *
 * <p>게시글(공지 포함), 게시판 댓글, 문서 댓글, 투표, 일정을 한곳에서 조회하고 삭제한다.
 * <ul>
 *   <li>모든 메서드 시작에서 관리자인지 확인한다 (🟢 OFF). 3-4 ON이면 이 확인을 건너뛴다 (🔴).</li>
 *   <li>삭제는 저장소를 직접 쓴다. 기존 서비스의 작성자 검사 메서드는 부르지 않는다.
 *       하위 데이터는 DB CASCADE로 함께 지워진다 (게시글→댓글·첨부, 투표→선택지·투표 기록, 문서 댓글→멘션).</li>
 *   <li>삭제하면 감사 로그 OPS_CONTENT_DELETE에 관리자(작업자)와 원래 작성자 id를 남긴다.</li>
 *   <li>수정은 이 API에 두지 않는다. 화면이 일반 상세 화면으로 이동해 수정한다.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class OpsContentService {

	private final OpsContentRepository opsContents;
	private final BoardPostRepository posts;
	private final BoardCommentRepository boardComments;
	private final DocumentCommentRepository documentComments;
	private final PollRepository polls;
	private final CalendarEventRepository events;
	private final BoardService boardService;
	private final AdminGuard adminGuard;
	private final AuditService audit;
	private final VulnToggle vulnToggle;

	/** 목록 — 종류별 최신순, 항목 필드는 type별로 다르다(OpsContentResponse). keyword가 비어 있으면 전체 */
	@Transactional(readOnly = true)
	public PageResponse<?> list(AppUser me, String typeRaw, String keyword, int page, int size) {
		requireAdmin(me);
		OpsContentType type = OpsContentType.from(typeRaw);
		String q = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
		Pageable pageable = PageRequest.of(page, size);
		PageResponse<?> result = switch (type) {
			case POSTS -> {
				Page<BoardPost> found = opsContents.searchPosts(q, pageable);
				Map<Long, Long> comments = counts(found.getContent().stream().map(BoardPost::getId).toList(),
						opsContents::countCommentsByPost);
				yield PageResponse.of(found, p -> OpsContentResponse.Post.of(p, comments.getOrDefault(p.getId(), 0L)));
			}
			case BOARD_COMMENTS -> PageResponse.of(opsContents.searchBoardComments(q, pageable),
					OpsContentResponse.BoardCommentItem::of);
			case DOCUMENT_COMMENTS -> PageResponse.of(opsContents.searchDocumentComments(q, pageable),
					OpsContentResponse.DocumentCommentItem::of);
			case POLLS -> {
				Page<Poll> found = opsContents.searchPolls(q, pageable);
				Map<Long, Long> voters = counts(found.getContent().stream().map(Poll::getId).toList(),
						opsContents::countVotersByPoll);
				LocalDateTime now = LocalDateTime.now();
				yield PageResponse.of(found,
						p -> OpsContentResponse.PollItem.of(p, voters.getOrDefault(p.getId(), 0L), now));
			}
			case EVENTS -> PageResponse.of(opsContents.searchEvents(q, pageable), OpsContentResponse.EventItem::of);
		};
		return result;
	}

	/** [id, 개수] 행을 id → 개수로. id가 없으면 쿼리하지 않는다(빈 IN 방지) */
	private static Map<Long, Long> counts(List<Long> ids, Function<Collection<Long>, List<Object[]>> query) {
		Map<Long, Long> result = new HashMap<>();
		if (ids.isEmpty()) {
			return result;
		}
		for (Object[] row : query.apply(ids)) {
			result.put((Long) row[0], ((Number) row[1]).longValue());
		}
		return result;
	}

	/** 삭제 — 없으면 404. 원래 작성자와 상관없이 지운다 */
	@Transactional
	public void delete(AppUser me, String typeRaw, Long id) {
		requireAdmin(me);
		OpsContentType type = OpsContentType.from(typeRaw);
		Long authorId = switch (type) {
			case POSTS -> {
				BoardPost post = posts.findById(id).orElseThrow(() -> notFound(type, id));
				Long author = post.getAuthor().getId();
				posts.delete(post);
				yield author;
			}
			case BOARD_COMMENTS -> {
				BoardComment comment = boardComments.findById(id).orElseThrow(() -> notFound(type, id));
				Long author = comment.getAuthor().getId();
				boardComments.delete(comment);
				yield author;
			}
			case DOCUMENT_COMMENTS -> {
				DocumentComment comment = documentComments.findById(id).orElseThrow(() -> notFound(type, id));
				Long author = comment.getAuthor().getId();
				documentComments.delete(comment);
				yield author;
			}
			case POLLS -> {
				Poll poll = polls.findById(id).orElseThrow(() -> notFound(type, id));
				Long author = poll.getAuthor().getId();
				polls.delete(poll);
				yield author;
			}
			case EVENTS -> {
				CalendarEvent event = events.findById(id).orElseThrow(() -> notFound(type, id));
				Long author = event.getOwner().getId();
				events.delete(event);
				yield author;
			}
		};
		audit.log(AuditEventType.OPS_CONTENT_DELETE, AuditResult.SUCCESS, me.getId(), type.targetType(), id,
				"type=" + type.path() + ", authorId=" + authorId);
	}

	/** 게시글 작성(공지 포함) — 작성은 기존 게시판 작성 로직을 그대로 쓴다. 공지는 직급 2 이상 */
	@Transactional
	public BoardPostDetailResponse createPost(AppUser me, String category, BoardPostCreateRequest request) {
		requireAdmin(me);
		return boardService.createPost(category, request, me.getPublicId());
	}

	private void requireAdmin(AppUser me) {
		// === [VULN 3-4] guideline:3-4 | owner:P3 | START ===
		if (!vulnToggle.on("3-4")) {   // 🟢 SECURE: 서버에서 관리자 확인 (일반 계정은 403)
			adminGuard.requireAdmin(me);
		}
		// 🔴 INSECURE(토글 on): 화면 메뉴만 숨기고 서버는 확인하지 않아 일반 계정도 콘텐츠를 조회, 삭제
		// === [VULN 3-4] END ===
	}

	private static BusinessException notFound(OpsContentType type, Long id) {
		return new BusinessException(ErrorCode.NOT_FOUND, "ops content not found: type=" + type.path() + ", id=" + id);
	}
}
// === [FEAT cms] END ===
