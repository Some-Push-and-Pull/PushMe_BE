// 소유: P4 현준
package com.rookies6.DoQFlowAI.dto.request;

import com.rookies6.DoQFlowAI.entity.Poll;
import com.rookies6.DoQFlowAI.entity.PollOption;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

/** 투표 만들기 < API 50 > — FE #83과 합의한 계약 { title, options: [문구], closesAt(ISO-8601 UTC) } */
public record PollCreateRequest(
		@NotBlank @Size(max = Poll.TITLE_MAX)
		String title,

		@NotNull @Size(min = PollOption.MIN_COUNT, max = PollOption.MAX_COUNT)
		List<@NotBlank @Size(max = PollOption.LABEL_MAX) String> options,

		@NotNull
		Instant closesAt
) {
}
