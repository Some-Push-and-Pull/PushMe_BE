// 소유: P4 현준
package com.rookies6.DoQFlowAI.dto.response;

import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.Message;
import java.time.Instant;

/** 쪽지 단건 < API 45 > — 목록 항목 + box(inbox 또는 sent), body, readAt, unreadCount */
public record MessageDetailResponse(
		Long messageId,
		String box,
		String peerId,
		String peerName,
		int peerRankLevel,
		String body,
		boolean read,
		Instant readAt,
		Instant createdAt,
		long unreadCount
) {
	public static MessageDetailResponse of(Message m, String box, AppUser peer, long unreadCount) {
		return new MessageDetailResponse(m.getId(), box, peer.getPublicId(), peer.getName(), peer.getRankLevel(),
				m.getBody(), m.getReadAt() != null, ApiTime.toInstant(m.getReadAt()), ApiTime.toInstant(m.getCreatedAt()), unreadCount);
	}
}
