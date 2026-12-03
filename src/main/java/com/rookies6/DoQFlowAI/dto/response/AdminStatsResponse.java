// 소유: P1 본영
package com.rookies6.DoQFlowAI.dto.response;

/**
 * 관리자 현황 통계 < API 37 > — 현준(P4)과 합의한 응답
 *
 * <ul>
 *   <li>userCount: 일반 사용자 계정 수 (role USER, 탈퇴 제외, 관리자 계정 제외)</li>
 *   <li>documentCount: 전체 문서 수</li>
 *   <li>weeklyUploadCount: 최근 7일(서버 시각) 동안 올라온 버전 수 (새 문서 포함). 스킬의 "최근 활동"을 대신한다</li>
 *   <li>pendingResetCount: 대기(PENDING) 중인 비밀번호 초기화 요청 수</li>
 * </ul>
 * 숫자만 넣는다. 이메일이나 사용자 목록은 넣지 않는다.
 */
public record AdminStatsResponse(
		long userCount,
		long documentCount,
		long weeklyUploadCount,
		long pendingResetCount
) {
}
