// 소유: P4 현준
package com.rookies6.DoQFlowAI.dto.response;

import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.Message;
import java.time.Instant;

/**
 * [VULN 5-2] 실습 전용 — 쪽지 응답에 보낸 사람, 받는 사람의 전체 이메일과 내부 userId 를 그대로 노출
 * 안전 응답(MessageItemResponse, MessageDetailResponse) 필드를 모두 담고 노출 필드만 더한다. 목록에서는 box, unreadCount 가 null
 */
public record MessageDebugResponse(
		Long messageId,
		String box,
		String peerId,
		String peerName,
		int peerRankLevel,
		String preview,
		String body,
		boolean read,
		Instant readAt,
		Instant createdAt,
		Long unreadCount,
		Long senderUserId,
		String senderEmail,
		String senderName,
		Long receiverUserId,
		String receiverEmail,
		String receiverName
) {
	public static MessageDebugResponse ofItem(Message m, AppUser peer) {
		return of(m, null, peer, null);
	}

	public static MessageDebugResponse ofDetail(Message m, String box, AppUser peer, long unreadCount) {
		return of(m, box, peer, unreadCount);
	}

	private static MessageDebugResponse of(Message m, String box, AppUser peer, Long unreadCount) {
		AppUser s = m.getSender();
		AppUser r = m.getReceiver();
		return new MessageDebugResponse(m.getId(), box, peer.getPublicId(), peer.getName(), peer.getRankLevel(),
				MessageItemResponse.preview(m.getBody()), m.getBody(), m.getReadAt() != null,
				ApiTime.toInstant(m.getReadAt()), ApiTime.toInstant(m.getCreatedAt()), unreadCount,
				s.getId(), s.getEmail(), s.getName(), r.getId(), r.getEmail(), r.getName());
	}
}
