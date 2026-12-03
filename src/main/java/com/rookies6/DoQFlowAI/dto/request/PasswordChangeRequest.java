// 소유: P1 본영
package com.rookies6.DoQFlowAI.dto.request;

import com.rookies6.DoQFlowAI.validation.PasswordPolicy;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 비밀번호 변경 요청 < API 32 >
 *
 * <p>새 비밀번호 검사는 회원가입과 같은 {@link PasswordPolicy}를 재사용한다.
 * 그래서 [VULN 3-1]을 켜면 회원가입과 비밀번호 변경이 한꺼번에 정책 검사를 건너뛴다(새 분기 코드 없음).
 */
public record PasswordChangeRequest(
        @NotBlank
        @Size(max = 64)
        String currentPassword,

        @NotBlank
        @PasswordPolicy
        String newPassword
) {
}