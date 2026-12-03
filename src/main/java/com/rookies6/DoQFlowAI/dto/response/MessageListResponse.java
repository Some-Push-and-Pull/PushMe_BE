// 소유: P4 현준
package com.rookies6.DoQFlowAI.dto.response;

import java.util.List;

/** 쪽지함 < API 43, 44 > { content, totalElements, unreadCount }. unreadCount 는 항상 받은 쪽지함 기준 */
public record MessageListResponse(
		List<?> content,
		long totalElements,
		long unreadCount
) {
}
