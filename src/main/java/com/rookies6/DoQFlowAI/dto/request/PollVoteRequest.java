// 소유: P4 현준
package com.rookies6.DoQFlowAI.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * 투표하기 < API 51 > { optionId }
 * weight 는 [VULN 8-1] 실습용이다. 토글이 꺼져 있으면 서버가 읽지 않는다(값이 와도 1표).
 */
public record PollVoteRequest(
		@NotNull @Positive
		Long optionId,

		Integer weight
) {
}
