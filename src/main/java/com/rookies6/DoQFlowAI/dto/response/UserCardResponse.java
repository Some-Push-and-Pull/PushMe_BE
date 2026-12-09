// 소유: P2 승혁
package com.rookies6.DoQFlowAI.dto.response;

/**
 * 미니 카드 < 명세 v2.19 4.4 > — 이름, 직급, 소속, 직책, 소개. 이메일과 내부 id는 넣지 않는다.
 * 소속과 직책은 배정된 조직 중 순서가 가장 앞선 하나. 미배정이면 null
 */
public record UserCardResponse(
		String name,
		int rankLevel,
		String unitName,
		String positionTitle,
		String bio
) {
}
