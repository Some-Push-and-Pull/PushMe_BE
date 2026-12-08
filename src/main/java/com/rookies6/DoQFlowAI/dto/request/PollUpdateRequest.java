// === [FEAT crud] owner:P3 | START ===
package com.rookies6.DoQFlowAI.dto.request;

import com.rookies6.DoQFlowAI.entity.Poll;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/**
 * 투표 수정 { title, closesAt(ISO-8601 UTC) } — 바꿀 값만 보낸다. null이면 그대로, 둘 다 없으면 400.
 * 제목 공백, 마감 시각이 서버 시각보다 앞이면 서비스가 400으로 거부한다. 선택지는 바꾸지 않는다.
 */
public record PollUpdateRequest(
		@Size(max = Poll.TITLE_MAX)
		String title,

		Instant closesAt
) {
}
// === [FEAT crud] END ===
