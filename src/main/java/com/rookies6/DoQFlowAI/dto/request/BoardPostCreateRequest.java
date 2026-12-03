// 소유: P2
package com.rookies6.DoQFlowAI.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BoardPostCreateRequest(
		@NotBlank(message = "제목을 입력해 주세요.")
		@Size(max = 200, message = "제목은 200자 이하로 입력해 주세요.")
		String title,

		@NotBlank(message = "본문을 입력해 주세요.")
		@Size(max = 10000, message = "본문은 10000자 이하로 입력해 주세요.")
		String body
) {
}
