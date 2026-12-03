// 소유: P4 현준
package com.rookies6.DoQFlowAI.dto.request;

import com.rookies6.DoQFlowAI.entity.Message;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 쪽지 보내기 < API 46 > — 현준(P4) FE와 합의한 계약 { receiverEmail, body } */
public record MessageSendRequest(
		@NotBlank @Email @Size(max = 255)
		String receiverEmail,

		@NotBlank @Size(max = Message.BODY_MAX)
		String body
) {
}
