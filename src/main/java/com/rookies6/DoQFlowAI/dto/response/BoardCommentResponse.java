// 소유: P2
package com.rookies6.DoQFlowAI.dto.response;

import com.rookies6.DoQFlowAI.entity.BoardComment;
import java.time.LocalDateTime;

public record BoardCommentResponse(
		Long id,
		Long postId,
		String body,
		BoardAuthorResponse author,
		boolean mine,
		LocalDateTime createdAt
) {
	public static BoardCommentResponse from(BoardComment comment, Long currentUserId) {
		boolean isMine = currentUserId != null
				&& comment.getAuthor() != null
				&& currentUserId.equals(comment.getAuthor().getId());
		return new BoardCommentResponse(
				comment.getId(),
				comment.getPost() != null ? comment.getPost().getId() : null,
				comment.getBody(),
				BoardAuthorResponse.from(comment.getAuthor()),
				isMine,
				comment.getCreatedAt()
		);
	}
}
