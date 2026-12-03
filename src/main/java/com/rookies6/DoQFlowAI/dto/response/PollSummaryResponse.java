// 소유: P4 현준
package com.rookies6.DoQFlowAI.dto.response;

import com.rookies6.DoQFlowAI.entity.Poll;
import java.time.Instant;
import java.time.LocalDateTime;

/**
 * 투표 목록 한 줄 < API 48 > { pollId, title, authorId, authorName, voterCount, closesAt, closed, voted, mine }
 * authorId 는 publicId(UUID). 시각은 ApiTime 으로 UTC(끝에 Z) 변환
 */
public record PollSummaryResponse(
		Long pollId,
		String title,
		String authorId,
		String authorName,
		long voterCount,
		Instant closesAt,
		boolean closed,
		boolean voted,
		boolean mine
) {
	public static PollSummaryResponse of(Poll p, long voterCount, boolean voted, Long meId, LocalDateTime now) {
		return new PollSummaryResponse(p.getId(), p.getTitle(), p.getAuthor().getPublicId(), p.getAuthor().getName(),
				voterCount, ApiTime.toInstant(p.getClosesAt()), p.isClosed(now), voted, p.isAuthoredBy(meId));
	}
}
