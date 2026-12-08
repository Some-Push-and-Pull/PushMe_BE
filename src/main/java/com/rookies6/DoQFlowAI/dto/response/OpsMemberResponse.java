// === [FEAT members] owner:P3 | START ===
package com.rookies6.DoQFlowAI.dto.response;

import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.service.AuditService;

/**
 * 운영 관리 > 사원 조회 한 줄 (🟢 안전 응답) — 이름, 직급, 상태, 마스킹 이메일, 마스킹 연락처.
 * 내부 id, publicId, 전체 이메일, 전체 연락처는 넣지 않는다.
 */
public record OpsMemberResponse(
		String name,
		int rankLevel,
		String status,
		String maskedEmail,
		String maskedPhone
) {

	public static OpsMemberResponse of(AppUser u, String phone) {
		return new OpsMemberResponse(u.getName(), u.getRankLevel(), u.getStatus().name(),
				AuditService.maskEmail(u.getEmail()), maskPhone(phone));
	}

	/** 010-1234-5678 → 010-****-5678. 앞 3자와 뒤 4자만 남기고 가운데 숫자를 가린다. 없으면 null */
	static String maskPhone(String phone) {
		if (phone == null || phone.isBlank()) {
			return null;
		}
		if (phone.length() <= 7) {
			return "***";
		}
		String head = phone.substring(0, 3);
		String middle = phone.substring(3, phone.length() - 4).replaceAll("[0-9]", "*");
		String tail = phone.substring(phone.length() - 4);
		return head + middle + tail;
	}
}
// === [FEAT members] END ===
