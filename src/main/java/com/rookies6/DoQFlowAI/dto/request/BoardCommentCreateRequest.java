// 소유: P2
package com.rookies6.DoQFlowAI.dto.request;

import jakarta.validation.constraints.NotBlank;

public record BoardCommentCreateRequest(
		@NotBlank(message = "댓글 내용을 입력해 주세요.")
		String body
) {
}
