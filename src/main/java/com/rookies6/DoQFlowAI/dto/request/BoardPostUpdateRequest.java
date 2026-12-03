// 소유: P2
package com.rookies6.DoQFlowAI.dto.request;

import jakarta.validation.constraints.Size;

public record BoardPostUpdateRequest(
		@Size(max = 200, message = "제목은 200자 이내여야 합니다.")
		String title,

		@Size(max = 10000, message = "본문은 10000자 이내여야 합니다.")
		String body
) {
}
