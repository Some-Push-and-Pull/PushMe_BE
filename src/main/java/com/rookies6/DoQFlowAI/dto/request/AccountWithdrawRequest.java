// 소유: P1 본영
package com.rookies6.DoQFlowAI.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 계정 탈퇴 요청 < API 36 > — 현준(P4)과 합의한 계약 { currentPassword }
 *
 * <p>userId는 [VULN 4-3] 실습용이다. 토글이 꺼져 있으면 서버가 이 값을 읽지 않고 로그인 사용자 본인만 탈퇴시킨다.
 * 값을 넣는 경우에도 내부 번호가 아니라 publicId(UUID)다.
 */
public record AccountWithdrawRequest(
		@NotBlank
		@Size(max = 64)
		String currentPassword,

		@Size(max = 36)
		String userId
) {
}
