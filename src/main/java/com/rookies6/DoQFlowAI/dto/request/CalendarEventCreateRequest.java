// 소유: P2
package com.rookies6.DoQFlowAI.dto.request;

/**
 * 일정 등록 < API 80 >. 등록자(ownerId)는 받지 않고 로그인 사용자로 정한다.
 * startAt, endAt은 ISO 8601 문자열(오프셋 포함 또는 서버 로컬 시각). 검사는 서비스에서 한다
 */
public record CalendarEventCreateRequest(
		String title,
		String startAt,
		String endAt,
		String visibility,
		Long documentId
) {
}
