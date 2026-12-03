// 소유: P2
package com.rookies6.DoQFlowAI.dto.response;

import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.BoardCategory;
import com.rookies6.DoQFlowAI.entity.BoardPost;
import java.time.LocalDateTime;

public record BoardPostSummaryResponse(
		Long postId,
		String category,
		String title,
		String authorName,
		int authorRankLevel,
		int commentCount,
		int attachmentCount,
		LocalDateTime createdAt
) {
	public static BoardPostSummaryResponse from(
			BoardPost post,
			int commentCount,
			int attachmentCount) {
		BoardCategory cat = post.getCategory();
		AppUser author = post.getAuthor();
		return new BoardPostSummaryResponse(
				post.getId(),
				cat != null ? cat.getPathValue() : null,
				post.getTitle(),
				author != null ? author.getName() : null,
				author != null ? author.getRankLevel() : 0,
				commentCount,
				attachmentCount,
				post.getCreatedAt()
		);
	}
}
