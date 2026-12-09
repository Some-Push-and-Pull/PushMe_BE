// 소유: P2 승혁
package com.rookies6.DoQFlowAI.service;

import com.rookies6.DoQFlowAI.dto.request.OrgUnitCreateRequest;
import com.rookies6.DoQFlowAI.dto.request.OrgUnitUpdateRequest;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.OrgUnit;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.repository.OrgMemberRepository;
import com.rookies6.DoQFlowAI.repository.OrgUnitRepository;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 조직도 편집 < 명세 v2.19 4.4 > — 직급 3만. 판정은 AdminGuard(요청마다 DB에서 읽은 직급).
 * 권한 검사를 대상 조회보다 먼저 해서 관리자가 아니면 대상 존재 여부와 관계없이 403. 취약 분기를 두지 않는다.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class OrgEditService {

	private static final int MAX_DEPTH = 100;

	private final OrgUnitRepository units;
	private final OrgMemberRepository members;
	private final AdminGuard adminGuard;

	/** POST /ops/org-units */
	public Map<String, Long> createUnit(AppUser me, OrgUnitCreateRequest req) {
		adminGuard.requireAdmin(me);
		OrgUnit parent = req.parentId() == null ? null : unitOrThrow(req.parentId());
		OrgUnit saved = units.save(OrgUnit.builder()
				.parent(parent)
				.name(req.name().trim())
				.sortOrder(req.sortOrder() == null ? 0 : req.sortOrder())
				.build());
		return Map.of("unitId", saved.getId());
	}

	/** PATCH /ops/org-units/{unitId}. 자기 자신이나 하위 조직을 상위로 두면 400 */
	public void updateUnit(AppUser me, Long unitId, OrgUnitUpdateRequest req) {
		adminGuard.requireAdmin(me);
		OrgUnit unit = unitOrThrow(unitId);
		OrgUnit parent = req.parentId() == null ? null : unitOrThrow(req.parentId());
		if (parent != null && isSelfOrDescendant(unit, parent)) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "org unit parent cycle: " + unitId);
		}
		unit.update(req.name().trim(), parent, req.sortOrder());
	}

	/** DELETE /ops/org-units/{unitId}. 하위 조직이나 구성원이 있으면 400 */
	public void deleteUnit(AppUser me, Long unitId) {
		adminGuard.requireAdmin(me);
		OrgUnit unit = unitOrThrow(unitId);
		if (units.existsByParentId(unitId) || members.existsByUnitId(unitId)) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "org unit not empty: " + unitId);
		}
		units.delete(unit);
	}

	private boolean isSelfOrDescendant(OrgUnit unit, OrgUnit candidateParent) {
		OrgUnit cursor = candidateParent;
		for (int depth = 0; cursor != null && depth < MAX_DEPTH; depth++) {
			if (cursor.getId().equals(unit.getId())) {
				return true;
			}
			cursor = cursor.getParent();
		}
		return cursor != null;
	}

	private OrgUnit unitOrThrow(Long unitId) {
		return units.findById(unitId)
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "org unit not found: " + unitId));
	}
}
