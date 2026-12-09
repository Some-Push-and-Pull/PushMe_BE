// 소유: P4 현준
package com.rookies6.DoQFlowAI.dto.request;

import com.rookies6.DoQFlowAI.entity.Message;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 쪽지 보내기 < API 46 > — { receiverEmail, receiverUuid, body }. 받는 사람은 둘 중 정확히 하나만 (명세 v2.19 4.6)
 * receiverUuid는 조직도에서 고른 사람, receiverEmail은 이메일 정확 일치 입력
 */
public record MessageSendRequest(
		@Email @Size(max = 255) String receiverEmail,
		@Size(max = 36) String receiverUuid,
		@NotBlank @Size(max = Message.BODY_MAX) String body
) {
	@AssertTrue(message = "receiver")
	public boolean isExactlyOneReceiver() {
		boolean byEmail = receiverEmail != null && !receiverEmail.isBlank();
		boolean byUuid = receiverUuid != null && !receiverUuid.isBlank();
		return byEmail ^ byUuid;
	}
}
