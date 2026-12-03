// 소유: P1 본영
package com.rookies6.DoQFlowAI.dto.response;

import com.rookies6.DoQFlowAI.entity.PasswordResetRequest;
import com.rookies6.DoQFlowAI.service.AuditService;
import java.time.Instant;

/**
 * 초기화 요청 한 줄 < API 34, 35 거절 > — 현준(P4)과 합의한 응답
 * { requestId, name, maskedEmail, status, requestedAt, handledAt }
 * 이메일은 마스킹, 내부 사용자 PK는 내보내지 않는다. 처리 전이면 handledAt은 null.
 */
public record PasswordResetRequestResponse(
		Long requestId,
		String name,
		String maskedEmail,
		String status,
		Instant requestedAt,
		Instant handledAt
) {
	public static PasswordResetRequestResponse of(PasswordResetRequest r) {
		return new PasswordResetRequestResponse(r.getId(), r.getUser().getName(),
				AuditService.maskEmail(r.getUser().getEmail()), r.getStatus().name(),
				ApiTime.toInstant(r.getRequestedAt()), ApiTime.toInstant(r.getHandledAt()));
	}
}
