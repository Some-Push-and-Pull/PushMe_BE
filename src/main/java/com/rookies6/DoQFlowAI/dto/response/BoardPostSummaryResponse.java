// 소유: P2
package com.rookies6.DoQFlowAI.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.BoardCategory;
import com.rookies6.DoQFlowAI.entity.BoardPost;
import java.time.Instant;

public record BoardPostSummaryResponse(
		Long postId,
		String category,
		String title,
		String authorName,
		int authorRankLevel,
		int commentCount,
		int attachmentCount,
		Instant createdAt,
		@JsonInclude(JsonInclude.Include.NON_NULL)
		String authorEmail
) {
	public static BoardPostSummaryResponse from(
			BoardPost post,
			int commentCount,
			int attachmentCount,
			boolean exposeAuthorEmail) {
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
				ApiTime.toInstant(post.getCreatedAt()),
				exposeAuthorEmail && author != null ? author.getEmail() : null
		);
	}
}
