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
		// === [FEAT crud] owner:P3 | START ===
		// 목록의 "(수정됨)" 표시용. 작성 시에는 createdAt과 같다
		Instant updatedAt,
		// === [FEAT crud] END ===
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
				ApiTime.toInstant(post.getUpdatedAt()),
				exposeAuthorEmail && author != null ? author.getEmail() : null
		);
	}
}
