// 소유: P2
package com.rookies6.DoQFlowAI.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BoardPostUpdateRequest(
		@NotBlank(message = "제목을 입력해 주세요.")
		@Size(max = 200, message = "제목은 200자 이내여야 합니다.")
		String title,

		@NotBlank(message = "내용을 입력해 주세요.")
		String content
) {
}
