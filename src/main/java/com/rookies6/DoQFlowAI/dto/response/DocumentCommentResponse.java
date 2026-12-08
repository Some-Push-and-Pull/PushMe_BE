// 소유: P2
package com.rookies6.DoQFlowAI.dto.response;

import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.DocumentComment;
import java.time.Instant;
import java.util.List;

public record DocumentCommentResponse(
		Long commentId,
		String body,
		String authorName,
		int authorRankLevel,
		boolean mine,
		List<MentionedUser> mentions,
		Instant createdAt,
		// === [FEAT crud] owner:P3 | START ===
		// 수정한 적 없으면 null
		Instant updatedAt
		// === [FEAT crud] END ===
) {
	public static DocumentCommentResponse from(DocumentComment comment, Long currentUserId, List<MentionedUser> mentions) {
		AppUser author = comment.getAuthor();
		boolean isMine = currentUserId != null && author != null && currentUserId.equals(author.getId());
		return new DocumentCommentResponse(
				comment.getId(),
				comment.getBody(),
				author != null ? author.getName() : null,
				author != null ? author.getRankLevel() : 0,
				isMine,
				mentions,
				ApiTime.toInstant(comment.getCreatedAt()),
				ApiTime.toInstant(comment.getUpdatedAt())
		);
	}

	/** 멘션된 사람은 이름과 직급만 내린다. uuid와 이메일은 넣지 않는다 */
	public record MentionedUser(String name, int rankLevel) {
		public static MentionedUser from(AppUser user) {
			return new MentionedUser(user.getName(), user.getRankLevel());
		}
	}
}
