// 소유: P2 승혁
package com.rookies6.DoQFlowAI.controller;

import com.rookies6.DoQFlowAI.dto.request.OrgMemberAssignRequest;
import com.rookies6.DoQFlowAI.dto.request.OrgMemberUpdateRequest;
import com.rookies6.DoQFlowAI.dto.request.OrgUnitCreateRequest;
import com.rookies6.DoQFlowAI.dto.request.OrgUnitUpdateRequest;
import com.rookies6.DoQFlowAI.dto.response.ApiResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.security.CurrentUser;
import com.rookies6.DoQFlowAI.service.OrgEditService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 조직도 편집 < 명세 v2.19 4.4 > — 직급 3만. 운영 관리 경로 /ops/** */
@RestController
@RequestMapping("/ops/org-units")
@RequiredArgsConstructor
public class OrgEditController {

	private final OrgEditService orgEditService;

	/** 조직 추가 → { unitId } */
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<Map<String, Long>> createUnit(@CurrentUser AppUser me, @Valid @RequestBody OrgUnitCreateRequest request) {
		return ApiResponse.ok(orgEditService.createUnit(me, request), "조직을 추가했어요.");
	}

	/** 이름, 상위, 순서 */
	@PatchMapping("/{unitId}")
	public ApiResponse<Void> updateUnit(@CurrentUser AppUser me, @PathVariable @Positive Long unitId,
			@Valid @RequestBody OrgUnitUpdateRequest request) {
		orgEditService.updateUnit(me, unitId, request);
		return ApiResponse.ok("조직을 저장했어요.");
	}

	/** 빈 조직 삭제 */
	@DeleteMapping("/{unitId}")
	public ApiResponse<Void> deleteUnit(@CurrentUser AppUser me, @PathVariable @Positive Long unitId) {
		orgEditService.deleteUnit(me, unitId);
		return ApiResponse.ok("조직을 삭제했어요.");
	}

	/** 구성원 배정 */
	@PostMapping("/{unitId}/members")
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<Void> assign(@CurrentUser AppUser me, @PathVariable @Positive Long unitId,
			@Valid @RequestBody OrgMemberAssignRequest request) {
		orgEditService.assign(me, unitId, request);
		return ApiResponse.ok("구성원을 배정했어요.");
	}

	/** 직책, 리더, 순서 */
	@PatchMapping("/{unitId}/members/{uuid}")
	public ApiResponse<Void> updateMember(@CurrentUser AppUser me, @PathVariable @Positive Long unitId,
			@PathVariable @Size(max = 36) String uuid, @Valid @RequestBody OrgMemberUpdateRequest request) {
		orgEditService.updateMember(me, unitId, uuid, request);
		return ApiResponse.ok("구성원을 저장했어요.");
	}

	/** 배정 해제 */
	@DeleteMapping("/{unitId}/members/{uuid}")
	public ApiResponse<Void> unassign(@CurrentUser AppUser me, @PathVariable @Positive Long unitId,
			@PathVariable @Size(max = 36) String uuid) {
		orgEditService.unassign(me, unitId, uuid);
		return ApiResponse.ok("배정을 해제했어요.");
	}
}
