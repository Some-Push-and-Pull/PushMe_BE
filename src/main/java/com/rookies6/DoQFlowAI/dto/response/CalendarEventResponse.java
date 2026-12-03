// 소유: P2
package com.rookies6.DoQFlowAI.dto.response;

import java.time.Instant;

/** 일정 < API 78~81 >. 등록자는 이름만, 연결 문서는 내가 볼 수 있을 때만 id와 이름을 내린다 */
public record CalendarEventResponse(
		Long eventId,
		String title,
		Instant startAt,
		Instant endAt,
		String visibility,
		String ownerName,
		boolean mine,
		Long documentId,
		String documentName
) {
}
