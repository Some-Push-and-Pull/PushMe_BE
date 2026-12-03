// 소유: P4 현준
package com.rookies6.DoQFlowAI.dto.response;

import java.time.Instant;
import java.util.List;

/** 투표 상세와 결과 < API 49, 51, 52 > — 목록 항목 + myOptionId, options[{ optionId, label, votes }], serverTime */
public record PollDetailResponse(
		Long pollId,
		String title,
		String authorId,
		String authorName,
		long voterCount,
		Instant closesAt,
		boolean closed,
		boolean voted,
		boolean mine,
		Long myOptionId,
		List<OptionResult> options,
		Instant serverTime
) {
	/** 선택지별 득표수. 매번 poll_vote 에서 센다 */
	public record OptionResult(Long optionId, String label, long votes) {
	}

	public static PollDetailResponse of(PollSummaryResponse s, Long myOptionId, List<OptionResult> options, Instant serverTime) {
		return new PollDetailResponse(s.pollId(), s.title(), s.authorId(), s.authorName(), s.voterCount(), s.closesAt(),
				s.closed(), s.voted(), s.mine(), myOptionId, options, serverTime);
	}
}
