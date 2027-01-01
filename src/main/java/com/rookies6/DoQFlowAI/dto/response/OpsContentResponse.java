// === [FEAT cms] owner:P3 | START ===
package com.rookies6.DoQFlowAI.dto.response;

import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.BoardComment;
import com.rookies6.DoQFlowAI.entity.BoardPost;
import com.rookies6.DoQFlowAI.entity.CalendarEvent;
import com.rookies6.DoQFlowAI.entity.DocumentComment;
import java.time.Instant;
import java.time.LocalDateTime;

/**
 * 운영 관리 > 콘텐츠 관리 목록 항목 — type별 필드 (FE 협의, #109). 작성자 이메일은 내리지 않는다.
 * 목록 형식은 PageResponse { content, page, size, totalElements }.
 */
public final class OpsContentResponse {

	private OpsContentResponse() {
	}

	/** posts — category는 화면 주소(/board/{category})에 그대로 쓰므로 게시판 API와 같은 소문자 경로 값 */
	public record Post(Long id, String category, String title, String authorName, Instant createdAt,
			long commentCount) {
		public static Post of(BoardPost p, long commentCount) {
			return new Post(p.getId(), p.getCategory().getPathValue(), p.getTitle(), name(p.getAuthor()),
					ApiTime.toInstant(p.getCreatedAt()), commentCount);
		}
	}

	/** board-comments — category는 댓글이 달린 게시글의 카테고리 */
	public record BoardCommentItem(Long id, Long postId, String category, String body, String authorName,
			Instant createdAt) {
		public static BoardCommentItem of(BoardComment c) {
			BoardPost post = c.getPost();
			return new BoardCommentItem(c.getId(), post.getId(), post.getCategory().getPathValue(), c.getBody(),
					name(c.getAuthor()), ApiTime.toInstant(c.getCreatedAt()));
		}
	}

	/** document-comments */
	public record DocumentCommentItem(Long id, Long documentId, String documentName, String body, String authorName,
			Instant createdAt) {
		public static DocumentCommentItem of(DocumentComment c) {
			return new DocumentCommentItem(c.getId(), c.getDocument().getId(), c.getDocument().getName(), c.getBody(),
					name(c.getAuthor()), ApiTime.toInstant(c.getCreatedAt()));
		}
	}

	/** polls — closed는 서버 시각 기준 */
	public record PollItem(Long id, String title, String authorName, Instant closesAt, boolean closed,
			long voterCount) {
		public static PollItem of(com.rookies6.DoQFlowAI.entity.Poll p, long voterCount, LocalDateTime now) {
			return new PollItem(p.getId(), p.getTitle(), name(p.getAuthor()), ApiTime.toInstant(p.getClosesAt()),
					p.isClosed(now), voterCount);
		}
	}

	/** events — 비공개 일정 포함 */
	public record EventItem(Long id, String title, String authorName, String visibility, Instant startAt,
			Instant endAt) {
		public static EventItem of(CalendarEvent e) {
			return new EventItem(e.getId(), e.getTitle(), name(e.getOwner()),
					e.getVisibility() == null ? null : e.getVisibility().name(),
					ApiTime.toInstant(e.getStartAt()), ApiTime.toInstant(e.getEndAt()));
		}
	}

	private static String name(AppUser u) {
		return u != null ? u.getName() : null;
	}
}
// === [FEAT cms] END ===
