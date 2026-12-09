// 소유: P2 승혁
package com.rookies6.DoQFlowAI.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 구성원 배정 < 명세 v2.19 4.4 > { userUuid, positionTitle, leader, sortOrder }. leader, sortOrder가 없으면 false, 0 */
public record OrgMemberAssignRequest(
		@NotBlank @Size(max = 36) String userUuid,
		@Size(max = 30) String positionTitle,
		Boolean leader,
		@Min(0) Integer sortOrder
) {
}
