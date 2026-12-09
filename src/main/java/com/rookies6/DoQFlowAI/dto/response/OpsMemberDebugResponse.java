// === [FEAT members] owner:P3 | START ===
package com.rookies6.DoQFlowAI.dto.response;

import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.service.AuditService;

/** [VULN 5-2] 실습 전용 — 사원 조회 응답에 내부 userId, 전체 이메일, 전체 연락처를 그대로 노출. 안전 응답 필드는 모두 유지 */
public record OpsMemberDebugResponse(
		Long userId,
		String name,
		int rankLevel,
		String status,
		String maskedEmail,
		String maskedPhone,
		String email,
		String phone
) {

	public static OpsMemberDebugResponse of(AppUser u, String phone) {
		return new OpsMemberDebugResponse(u.getId(), u.getName(), u.getRankLevel(), u.getStatus().name(),
				AuditService.maskEmail(u.getEmail()), OpsMemberResponse.maskPhone(phone), u.getEmail(), phone);
	}
}
// === [FEAT members] END ===
