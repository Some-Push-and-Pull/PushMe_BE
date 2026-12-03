// 소유: P2
package com.rookies6.DoQFlowAI.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BoardCommentCreateRequest(
		@NotBlank(message = "댓글 내용을 입력해 주세요.")
		@Size(max = 1000, message = "댓글은 1000자 이하로 입력해 주세요.")
		String body
) {
}
