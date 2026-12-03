// 소유: P2
package com.rookies6.DoQFlowAI.dto.request;

import jakarta.validation.constraints.NotNull;

/** 공유 링크 만들기 < API 60 >. 만료 기간은 1, 7, 30일 중 하나 (서비스에서 확인) */
public record ShareLinkCreateRequest(
		@NotNull(message = "만료 기간을 골라 주세요.")
		Integer expiresInDays
) {
}
