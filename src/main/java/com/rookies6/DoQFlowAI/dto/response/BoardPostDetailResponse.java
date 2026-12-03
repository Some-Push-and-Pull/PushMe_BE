// 소유: P2
package com.rookies6.DoQFlowAI.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.BoardCategory;
import com.rookies6.DoQFlowAI.entity.BoardPost;
import java.time.LocalDateTime;
import java.util.List;

public record BoardPostDetailResponse(
		Long postId,
		String category,
		String title,
		String body,
		String authorName,
		int authorRankLevel,
		boolean mine,
		LocalDateTime createdAt,
		LocalDateTime updatedAt,
		List<BoardAttachmentResponse> attachments,
		@JsonInclude(JsonInclude.Include.NON_NULL)
		String authorEmail
) {
	public static BoardPostDetailResponse from(
			BoardPost post,
			Long currentUserId,
			List<BoardAttachmentResponse> attachments,
			boolean exposeAuthorEmail) {
		BoardCategory cat = post.getCategory();
		AppUser author = post.getAuthor();
		boolean isMine = currentUserId != null
				&& author != null
				&& currentUserId.equals(author.getId());
		return new BoardPostDetailResponse(
				post.getId(),
				cat != null ? cat.getPathValue() : null,
				post.getTitle(),
				post.getContent(),
				author != null ? author.getName() : null,
				author != null ? author.getRankLevel() : 0,
				isMine,
				post.getCreatedAt(),
				post.getUpdatedAt(),
				attachments,
				exposeAuthorEmail && author != null ? author.getEmail() : null
		);
	}
}
