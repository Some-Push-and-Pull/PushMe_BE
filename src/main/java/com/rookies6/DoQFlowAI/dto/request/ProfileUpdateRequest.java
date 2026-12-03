// 소유: P1 본영
package com.rookies6.DoQFlowAI.dto.request;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 내 프로필 수정 < API 29 > — 현준(P4)과 합의한 계약 { phone, bio }
 *
 * <p>null이면 그 칸은 바꾸지 않고, 빈 문자열이면 지운다.
 * rankLevel과 role은 [VULN 4-5] 실습용이다. 토글이 꺼져 있으면 서버가 읽지 않는다(값이 와도 무시).
 */
public record ProfileUpdateRequest(
		@Pattern(regexp = "^[0-9-]{0,20}$", message = "연락처는 숫자와 - 만 20자까지 입력할 수 있습니다.")
		String phone,

		@Size(max = 200)
		String bio,

		Integer rankLevel,

		String role
) {
}
