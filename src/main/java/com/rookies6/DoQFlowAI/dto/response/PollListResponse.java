// 소유: P4 현준
package com.rookies6.DoQFlowAI.dto.response;

import java.time.Instant;
import java.util.List;

/** 투표 목록 < API 48 > { content, serverTime }. FE 는 serverTime 기준으로 남은 시간을 계산한다 */
public record PollListResponse(
		List<PollSummaryResponse> content,
		Instant serverTime
) {
}
