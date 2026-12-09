// 소유: P2 승혁
package com.rookies6.DoQFlowAI.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 조직 수정 < 명세 v2.19 4.4 > { name, parentId, sortOrder } 세 값을 함께 보낸다. parentId가 null이면 최상위로 옮긴다 */
public record OrgUnitUpdateRequest(
		@NotBlank @Size(max = 50) String name,
		Long parentId,
		@NotNull @Min(0) Integer sortOrder
) {
}
