// === [FEAT crud] owner:P3 | START ===
package com.rookies6.DoQFlowAI.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 문서 댓글 수정 — 본문만 바꾼다(멘션은 그대로). 검증은 작성(DocumentCommentCreateRequest)과 같다 */
public record DocumentCommentUpdateRequest(
		@NotBlank(message = "댓글을 입력해 주세요.")
		@Size(max = 1000, message = "댓글은 1000자 이하로 입력해 주세요.")
		String body
) {
}
// === [FEAT crud] END ===
