// 소유: P2
package com.rookies6.DoQFlowAI.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.BoardComment;
import java.time.LocalDateTime;

public record BoardCommentResponse(
		Long commentId,
		String body,
		String authorName,
		int authorRankLevel,
		boolean mine,
		LocalDateTime createdAt,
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
				comment.getCreatedAt(),
				exposeAuthorEmail && author != null ? author.getEmail() : null
		);
	}
}
