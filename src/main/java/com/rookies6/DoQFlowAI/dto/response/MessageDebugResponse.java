// 소유: P4 현준
package com.rookies6.DoQFlowAI.dto.response;

import com.rookies6.DoQFlowAI.entity.Message;
import java.time.Instant;

/** [VULN 5-2] 실습 전용 — 쪽지 응답에 보낸 사람, 받는 사람의 전체 이메일과 내부 userId 를 그대로 노출 */
public record MessageDebugResponse(
		Long messageId,
		Long senderUserId,
		String senderEmail,
		String senderName,
		Long receiverUserId,
		String receiverEmail,
		String receiverName,
		String body,
		boolean read,
		Instant createdAt
) {
	public static MessageDebugResponse of(Message m) {
		return new MessageDebugResponse(m.getId(), m.getSender().getId(), m.getSender().getEmail(), m.getSender().getName(),
				m.getReceiver().getId(), m.getReceiver().getEmail(), m.getReceiver().getName(), m.getBody(),
				m.getReadAt() != null, ApiTime.toInstant(m.getCreatedAt()));
	}
}
