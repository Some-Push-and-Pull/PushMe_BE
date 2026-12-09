// 소유: P2 승혁
package com.rookies6.DoQFlowAI.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 조직 추가 < 명세 v2.19 4.4 > { name, parentId, sortOrder }. parentId가 없으면 최상위, sortOrder가 없으면 0 */
public record OrgUnitCreateRequest(
		@NotBlank @Size(max = 50) String name,
		Long parentId,
		@Min(0) Integer sortOrder
) {
}
