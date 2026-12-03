// 소유: P1 본영
package com.rookies6.DoQFlowAI.dto.response;

import java.time.LocalDateTime;

/**
 * 승인 결과 < API 35 승인 > — 34 항목 + tempPassword (현준(P4)과 합의한 응답)
 * tempPassword는 이 응답에서 딱 한 번만 내려간다. DB에는 해시만 있고 다시 조회할 방법이 없다.
 */
public record PasswordResetDecisionResponse(
		Long requestId,
		String name,
		String maskedEmail,
		String status,
		LocalDateTime requestedAt,
		LocalDateTime handledAt,
		String tempPassword
) {
	public static PasswordResetDecisionResponse of(PasswordResetRequestResponse item, String tempPassword) {
		return new PasswordResetDecisionResponse(item.requestId(), item.name(), item.maskedEmail(),
				item.status(), item.requestedAt(), item.handledAt(), tempPassword);
	}
}
