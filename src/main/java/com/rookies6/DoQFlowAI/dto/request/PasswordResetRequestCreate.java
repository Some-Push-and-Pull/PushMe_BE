// 소유: P1 본영
package com.rookies6.DoQFlowAI.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 비밀번호 초기화 요청 < API 33 > — 로그인 없이 이메일만 받는다 */
public record PasswordResetRequestCreate(
		@NotBlank
		@Size(max = 255)
		String email
) {
}
