// 소유: P2
package com.rookies6.DoQFlowAI.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public record DocumentCommentCreateRequest(
		@NotBlank(message = "댓글을 입력해 주세요.")
		@Size(max = 1000, message = "댓글은 1000자 이하로 입력해 주세요.")
		String body,

		@Size(max = 10, message = "멘션은 10명까지 할 수 있습니다.")
		List<String> mentionUuids
) {
}
