// 소유: P4 현준
package com.rookies6.DoQFlowAI.dto.response;

import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.Message;
import java.time.Instant;

/**
 * 쪽지 목록 한 줄 < API 43, 44 > { messageId, peerId, peerName, peerRankLevel, preview, read, createdAt }
 * peer 는 받은 쪽지함이면 보낸 사람, 보낸 쪽지함이면 받는 사람이다. peerId 는 publicId(UUID), 이메일과 내부 번호는 넣지 않는다.
 */
public record MessageItemResponse(
		Long messageId,
		String peerId,
		String peerName,
		int peerRankLevel,
		String preview,
		boolean read,
		Instant createdAt
) {
	static final int PREVIEW_MAX = 60;

	public static MessageItemResponse of(Message m, AppUser peer) {
		return new MessageItemResponse(m.getId(), peer.getPublicId(), peer.getName(), peer.getRankLevel(),
				preview(m.getBody()), m.getReadAt() != null, ApiTime.toInstant(m.getCreatedAt()));
	}

	static String preview(String body) {
		return body.length() <= PREVIEW_MAX ? body : body.substring(0, PREVIEW_MAX);
	}
}
