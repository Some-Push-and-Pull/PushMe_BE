// 소유: P2
package com.rookies6.DoQFlowAI.dto.response;

import com.rookies6.DoQFlowAI.entity.DocumentShareLink;
import java.time.Instant;

/** 내 공유 링크 목록 항목 < API 61 >. 토큰과 해시는 넣지 않는다 */
public record ShareLinkResponse(Long shareLinkId, Instant expiresAt, boolean revoked, Instant createdAt) {

	public static ShareLinkResponse from(DocumentShareLink link) {
		return new ShareLinkResponse(
				link.getId(),
				ApiTime.toInstant(link.getExpiresAt()),
				link.isRevoked(),
				ApiTime.toInstant(link.getCreatedAt()));
	}
}
