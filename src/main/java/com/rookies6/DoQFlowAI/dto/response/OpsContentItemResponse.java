// === [FEAT cms] owner:P3 | START ===
package com.rookies6.DoQFlowAI.dto.response;

import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.BoardComment;
import com.rookies6.DoQFlowAI.entity.BoardPost;
import com.rookies6.DoQFlowAI.entity.CalendarEvent;
import com.rookies6.DoQFlowAI.entity.DocumentComment;
import com.rookies6.DoQFlowAI.entity.Poll;
import java.time.Instant;

/**
 * 운영 관리 > 콘텐츠 관리 목록 한 줄
 *
 * <ul>
 *   <li>type: posts, board-comments, document-comments, polls, events</li>
 *   <li>category: 게시글은 카테고리(NOTICE 등), 일정은 공개 범위. 그 외 null</li>
 *   <li>title: 게시글, 투표, 일정의 제목. 댓글은 null</li>
 *   <li>summary: 게시글 본문, 댓글 본문의 앞 100자. 그 외 null</li>
 *   <li>parentId: 게시판 댓글은 게시글 id, 문서 댓글은 문서 id. 화면이 상세로 이동할 때 쓴다. 그 외 null</li>
 * </ul>
 * 작성자 이메일은 내리지 않는다.
 */
public record OpsContentItemResponse(
		String type,
		Long id,
		String category,
		String title,
		String summary,
		Long parentId,
		String authorName,
		int authorRankLevel,
		Instant createdAt
) {

	static final int SUMMARY_MAX = 100;

	public static OpsContentItemResponse fromPost(BoardPost p) {
		return of("posts", p.getId(), p.getCategory().name(), p.getTitle(), summary(p.getContent()), null,
				p.getAuthor(), p.getCreatedAt());
	}

	public static OpsContentItemResponse fromBoardComment(BoardComment c) {
		return of("board-comments", c.getId(), null, null, summary(c.getBody()), c.getPost().getId(),
				c.getAuthor(), c.getCreatedAt());
	}

	public static OpsContentItemResponse fromDocumentComment(DocumentComment c) {
		return of("document-comments", c.getId(), null, null, summary(c.getBody()), c.getDocument().getId(),
				c.getAuthor(), c.getCreatedAt());
	}

	public static OpsContentItemResponse fromPoll(Poll p) {
		return of("polls", p.getId(), null, p.getTitle(), null, null, p.getAuthor(), p.getCreatedAt());
	}

	public static OpsContentItemResponse fromEvent(CalendarEvent e) {
		return of("events", e.getId(), e.getVisibility() == null ? null : e.getVisibility().name(), e.getTitle(),
				null, null, e.getOwner(), e.getCreatedAt());
	}

	private static OpsContentItemResponse of(String type, Long id, String category, String title, String summary,
			Long parentId, AppUser author, java.time.LocalDateTime createdAt) {
		return new OpsContentItemResponse(type, id, category, title, summary, parentId,
				author != null ? author.getName() : null,
				author != null ? author.getRankLevel() : 0,
				ApiTime.toInstant(createdAt));
	}

	static String summary(String text) {
		if (text == null) {
			return null;
		}
		return text.length() <= SUMMARY_MAX ? text : text.substring(0, SUMMARY_MAX);
	}
}
// === [FEAT cms] END ===
