// 소유: P2 승혁
package com.rookies6.DoQFlowAI.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/** GET /org-chart < 명세 v2.19 4.4 >. 미배정 목록은 관리자 응답에만 들어간다 */
public record OrgChartResponse(
		List<OrgUnitNodeResponse> units,
		@JsonInclude(JsonInclude.Include.NON_NULL)
		List<OrgPersonResponse> unassigned
) {
}
