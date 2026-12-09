// 소유: P2 승혁
package com.rookies6.DoQFlowAI.dto.response;

import java.util.List;

/** 조직도 트리의 조직 하나 < 명세 v2.19 4.4 >. members는 활성 계정만, children은 하위 조직 */
public record OrgUnitNodeResponse(
		Long unitId,
		String name,
		int sortOrder,
		List<OrgPersonResponse> members,
		List<OrgUnitNodeResponse> children
) {
}
