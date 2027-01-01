package com.rookies6.DoQFlowAI.dto.request;

import jakarta.validation.constraints.NotBlank;

/**
 * 이메일로 사용자 조회 요청 (POST /users/lookup).
 * @Email은 붙이지 않는다. 형식 검사는 UserController가 3-3 OFF일 때만 한다.
 */
public record UserLookupRequest(@NotBlank String email) {
}
