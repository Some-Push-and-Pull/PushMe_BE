// 소유: P1 본영
package com.rookies6.DoQFlowAI.dto.request;

import jakarta.validation.constraints.NotNull;

/**
 * 직급 변경 요청 < API 38 > — { rankLevel: 1 | 2 }
 * 1과 2만 허용하는 검사는 서비스에 둔다([VULN 1-3] 토글로 끌 수 있게). 어노테이션으로 막으면 토글로 끌 수 없다.
 */
public record RankChangeRequest(
		@NotNull
		Integer rankLevel
) {
}
