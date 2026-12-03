// 소유: P1 본영
package com.rookies6.DoQFlowAI.dto.response;

import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.service.AuditService;
import java.time.Instant;

/**
 * 사용자 관리 목록 항목 < API 39~42, 38 > — 현준(P4)과 합의한 응답
 * { userId, name, maskedEmail, rankLevel, status, createdAt }
 * userId는 DB 내부 번호가 아니라 publicId(UUID)다. 비밀번호 해시와 전체 이메일은 넣지 않는다.
 */
public record AdminUserResponse(
		String userId,
		String name,
		String maskedEmail,
		int rankLevel,
		String status,
		Instant createdAt
) {
	public static AdminUserResponse of(AppUser u) {
		return new AdminUserResponse(u.getPublicId(), u.getName(), AuditService.maskEmail(u.getEmail()),
				u.getRankLevel(), u.getStatus().name(), ApiTime.toInstant(u.getCreatedAt()));
	}
}
