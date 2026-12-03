// 소유: P1 본영
package com.rookies6.DoQFlowAI.dto.response;

import com.rookies6.DoQFlowAI.entity.AppUser;
import java.time.Instant;

/** [VULN 5-2] 실습 전용 — 사용자 관리 응답에 전체 이메일과 비밀번호 해시를 그대로 노출 */
public record AdminUserDebugResponse(
		String userId,
		String name,
		String email,
		String passwordHash,
		int rankLevel,
		String status,
		Instant createdAt
) {
	public static AdminUserDebugResponse of(AppUser u) {
		return new AdminUserDebugResponse(u.getPublicId(), u.getName(), u.getEmail(), u.getPasswordHash(),
				u.getRankLevel(), u.getStatus().name(), ApiTime.toInstant(u.getCreatedAt()));
	}
}
