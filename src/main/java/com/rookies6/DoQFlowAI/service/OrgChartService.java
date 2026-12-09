// 소유: P2 승혁
package com.rookies6.DoQFlowAI.service;

import com.rookies6.DoQFlowAI.dto.response.OrgChartResponse;
import com.rookies6.DoQFlowAI.dto.response.OrgPersonResponse;
import com.rookies6.DoQFlowAI.dto.response.OrgUnitNodeResponse;
import com.rookies6.DoQFlowAI.dto.response.UserCardResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.OrgMember;
import com.rookies6.DoQFlowAI.entity.OrgUnit;
import com.rookies6.DoQFlowAI.entity.UserProfile;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.repository.AppUserRepository;
import com.rookies6.DoQFlowAI.repository.OrgMemberRepository;
import com.rookies6.DoQFlowAI.repository.OrgUnitRepository;
import com.rookies6.DoQFlowAI.repository.UserProfileRepository;
import com.rookies6.DoQFlowAI.service.ProfileService.ProfileImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 조직도 조회 < 명세 v2.19 4.4, 4.5 > — 로그인 사용자. 취약 분기를 두지 않는다.
 * 활성 계정만 내보내고, 이메일과 내부 id는 넣지 않는다. 미배정 목록은 관리자 응답에만.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrgChartService {

	private final OrgUnitRepository units;
	private final OrgMemberRepository members;
	private final AppUserRepository users;
	private final UserProfileRepository profiles;
	private final ProfileImageStorage storage;

	/** GET /org-chart */
	public OrgChartResponse chart(AppUser me) {
		Set<Long> withImage = imageOwners();
		Set<Long> assigned = new HashSet<>();
		Map<Long, List<OrgPersonResponse>> membersByUnit = new HashMap<>();
		for (OrgMember m : members.findAllWithUserAndUnit()) {
			AppUser u = m.getUser();
			assigned.add(u.getId());
			if (!u.isActive()) {
				continue;
			}
			membersByUnit.computeIfAbsent(m.getUnit().getId(), k -> new ArrayList<>())
					.add(OrgPersonResponse.of(u, m.getPositionTitle(), m.isLeader(), withImage.contains(u.getId()), me));
		}

		Map<Long, List<OrgUnit>> childrenByParent = new HashMap<>();
		for (OrgUnit unit : units.findAllByOrderBySortOrderAscIdAsc()) {
			childrenByParent.computeIfAbsent(unit.getParentId(), k -> new ArrayList<>()).add(unit);
		}
		List<OrgUnitNodeResponse> tree = nodes(null, childrenByParent, membersByUnit, new HashSet<>());

		List<OrgPersonResponse> unassigned = null;
		if (me.isAdmin()) {
			unassigned = users.findAll().stream()
					.filter(AppUser::isActive)
					.filter(u -> !assigned.contains(u.getId()))
					.sorted(Comparator.comparing(AppUser::getName).thenComparing(AppUser::getId))
					.map(u -> OrgPersonResponse.of(u, null, false, withImage.contains(u.getId()), me))
					.toList();
		}
		return new OrgChartResponse(tree, unassigned);
	}

	/** GET /users/{uuid}/card. 없거나 비활성이면 같은 404 */
	public UserCardResponse card(String uuid) {
		AppUser u = activeUser(uuid);
		OrgMember first = members.findAllByUserIdWithUnit(u.getId()).stream().findFirst().orElse(null);
		String bio = profiles.findById(u.getId()).map(UserProfile::getBio).orElse(null);
		return new UserCardResponse(u.getName(), u.getRankLevel(),
				first == null ? null : first.getUnit().getName(),
				first == null ? null : first.getPositionTitle(),
				bio);
	}

	/** GET /users/{uuid}/image. 없거나 비활성이거나 이미지가 없으면 같은 404 */
	public ProfileImage image(String uuid) {
		AppUser u = activeUser(uuid);
		UserProfile profile = profiles.findById(u.getId())
				.filter(UserProfile::hasImage)
				.filter(p -> storage.exists(p.getImageFilename()))
				.orElseThrow(OrgChartService::notFound);
		return new ProfileImage(storage.read(profile.getImageFilename()), profile.getImageContentType());
	}

	private AppUser activeUser(String uuid) {
		return users.findByPublicId(uuid)
				.filter(AppUser::isActive)
				.orElseThrow(OrgChartService::notFound);
	}

	private static BusinessException notFound() {
		return new BusinessException(ErrorCode.NOT_FOUND, "user card not found");
	}

	private List<OrgUnitNodeResponse> nodes(Long parentId, Map<Long, List<OrgUnit>> childrenByParent,
			Map<Long, List<OrgPersonResponse>> membersByUnit, Set<Long> visited) {
		List<OrgUnitNodeResponse> result = new ArrayList<>();
		for (OrgUnit unit : childrenByParent.getOrDefault(parentId, List.of())) {
			if (!visited.add(unit.getId())) {
				continue;
			}
			result.add(new OrgUnitNodeResponse(unit.getId(), unit.getName(), unit.getSortOrder(),
					membersByUnit.getOrDefault(unit.getId(), List.of()),
					nodes(unit.getId(), childrenByParent, membersByUnit, visited)));
		}
		return result;
	}

	private Set<Long> imageOwners() {
		return profiles.findAll().stream()
				.filter(UserProfile::hasImage)
				.map(UserProfile::getUserId)
				.collect(Collectors.toSet());
	}
}
