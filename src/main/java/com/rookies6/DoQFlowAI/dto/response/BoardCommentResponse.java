// 소유: P2
package com.rookies6.DoQFlowAI.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.BoardComment;
import java.time.Instant;

public record BoardCommentResponse(
		Long commentId,
		String body,
		String authorName,
		int authorRankLevel,
		boolean mine,
		Instant createdAt,
		// === [FEAT crud] owner:P3 | START ===
		// 수정한 적 없으면 null
		Instant updatedAt,
		// === [FEAT crud] END ===
		@JsonInclude(JsonInclude.Include.NON_NULL)
		String authorEmail
) {
	public static BoardCommentResponse from(BoardComment comment, Long currentUserId, boolean exposeAuthorEmail) {
		AppUser author = comment.getAuthor();
		boolean isMine = currentUserId != null
				&& author != null
				&& currentUserId.equals(author.getId());
		return new BoardCommentResponse(
				comment.getId(),
				comment.getBody(),
				author != null ? author.getName() : null,
				author != null ? author.getRankLevel() : 0,
				isMine,
				ApiTime.toInstant(comment.getCreatedAt()),
				ApiTime.toInstant(comment.getUpdatedAt()),
				exposeAuthorEmail && author != null ? author.getEmail() : null
		);
	}
}
