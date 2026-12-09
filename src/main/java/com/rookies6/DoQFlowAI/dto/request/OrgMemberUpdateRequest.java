// 소유: P2 승혁
package com.rookies6.DoQFlowAI.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 구성원 수정 < 명세 v2.19 4.4 > { positionTitle, leader, sortOrder } 세 값을 함께 보낸다. positionTitle이 null이면 직책 없음 */
public record OrgMemberUpdateRequest(
		@Size(max = 30) String positionTitle,
		@NotNull Boolean leader,
		@NotNull @Min(0) Integer sortOrder
) {
}
