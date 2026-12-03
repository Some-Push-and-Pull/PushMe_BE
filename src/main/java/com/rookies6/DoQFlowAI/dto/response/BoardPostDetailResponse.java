// 소유: P2
package com.rookies6.DoQFlowAI.dto.response;

import com.rookies6.DoQFlowAI.entity.BoardCategory;
import com.rookies6.DoQFlowAI.entity.BoardPost;
import java.time.LocalDateTime;
import java.util.List;

public record BoardPostDetailResponse(
		Long id,
		String category,
		String title,
		String content,
		BoardAuthorResponse author,
		boolean mine,
		List<BoardAttachmentResponse> attachments,
		LocalDateTime createdAt,
		LocalDateTime updatedAt
) {
	public static BoardPostDetailResponse from(
			BoardPost post,
			Long currentUserId,
			List<BoardAttachmentResponse> attachments) {
		BoardCategory cat = post.getCategory();
		boolean isMine = currentUserId != null
				&& post.getAuthor() != null
				&& currentUserId.equals(post.getAuthor().getId());
		return new BoardPostDetailResponse(
				post.getId(),
				cat != null ? cat.getPathValue() : null,
				post.getTitle(),
				post.getContent(),
				BoardAuthorResponse.from(post.getAuthor()),
				isMine,
				attachments,
				post.getCreatedAt(),
				post.getUpdatedAt()
		);
	}
}
