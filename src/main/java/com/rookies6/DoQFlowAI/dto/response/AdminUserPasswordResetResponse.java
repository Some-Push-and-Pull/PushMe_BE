// 소유: P1 본영
package com.rookies6.DoQFlowAI.dto.response;

import java.time.LocalDateTime;

/**
 * 관리자 직접 비밀번호 초기화 결과 < API 42 > — 39 항목 + tempPassword
 * tempPassword는 이 응답에서 딱 한 번만 내려간다. DB에는 해시만 있다.
 */
public record AdminUserPasswordResetResponse(
		String userId,
		String name,
		String maskedEmail,
		int rankLevel,
		String status,
		LocalDateTime createdAt,
		String tempPassword
) {
	public static AdminUserPasswordResetResponse of(AdminUserResponse item, String tempPassword) {
		return new AdminUserPasswordResetResponse(item.userId(), item.name(), item.maskedEmail(),
				item.rankLevel(), item.status(), item.createdAt(), tempPassword);
	}
}
