// 소유: P2
package com.rookies6.DoQFlowAI.dto.response;

import java.time.Instant;

/** 공유 링크 만들기 응답 < API 60 >. 토큰 원문은 이 응답에서 한 번만 내려가고 다시 볼 수 없다 */
public record ShareLinkCreateResponse(Long shareLinkId, String token, Instant expiresAt) {
}
