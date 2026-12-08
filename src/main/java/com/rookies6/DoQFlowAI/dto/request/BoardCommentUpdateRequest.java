// === [FEAT crud] owner:P3 | START ===
package com.rookies6.DoQFlowAI.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 게시판 댓글 수정. 검증은 작성(BoardCommentCreateRequest)과 같다 */
public record BoardCommentUpdateRequest(
		@NotBlank(message = "댓글 내용을 입력해 주세요.")
		@Size(max = 1000, message = "댓글은 1000자 이하로 입력해 주세요.")
		String body
) {
}
// === [FEAT crud] END ===
