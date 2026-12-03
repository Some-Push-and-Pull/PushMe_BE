// 소유: P2
package com.rookies6.DoQFlowAI.dto.response;

import com.rookies6.DoQFlowAI.entity.BoardCategory;
import com.rookies6.DoQFlowAI.entity.BoardPost;
import java.time.LocalDateTime;

public record BoardPostSummaryResponse(
		Long id,
		String category,
		String title,
		BoardAuthorResponse author,
		boolean mine,
		int commentCount,
		int attachmentCount,
		LocalDateTime createdAt,
		LocalDateTime updatedAt
) {
	public static BoardPostSummaryResponse from(
			BoardPost post,
			Long currentUserId,
			int commentCount,
			int attachmentCount) {
		BoardCategory cat = post.getCategory();
		boolean isMine = currentUserId != null
				&& post.getAuthor() != null
				&& currentUserId.equals(post.getAuthor().getId());
		return new BoardPostSummaryResponse(
				post.getId(),
				cat != null ? cat.getPathValue() : null,
				post.getTitle(),
				BoardAuthorResponse.from(post.getAuthor()),
				isMine,
				commentCount,
				attachmentCount,
				post.getCreatedAt(),
				post.getUpdatedAt()
		);
	}
}
