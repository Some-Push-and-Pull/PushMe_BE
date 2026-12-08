// === [FEAT members] owner:P3 | START ===
package com.rookies6.DoQFlowAI.service;

import com.rookies6.DoQFlowAI.dto.response.OpsMemberDebugResponse;
import com.rookies6.DoQFlowAI.dto.response.OpsMemberResponse;
import com.rookies6.DoQFlowAI.dto.response.PageResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.UserProfile;
import com.rookies6.DoQFlowAI.exception.ForbiddenException;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.OpsMemberRepository;
import com.rookies6.DoQFlowAI.repository.UserProfileRepository;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 운영 관리 > 사원 조회 (PUSHME.md 2차 확장 6-3) — 팀장 이상, 읽기 전용
 *
 * <p>관리자(직급 3)는 목록에서 뺀다. 🟢 OFF는 이메일, 연락처를 마스킹하고 내부 id를 넣지 않는다.
 * 🔴 5-2 ON이면 내부 userId, 전체 이메일, 전체 연락처를 그대로 내보낸다.
 */
@Service
@RequiredArgsConstructor
public class OpsMemberService {

	private final OpsMemberRepository members;
	private final UserProfileRepository profiles;
	private final VulnToggle vulnToggle;

	@Transactional(readOnly = true)
	public PageResponse<?> list(AppUser me, String keyword, int page, int size) {
		if (me == null || !me.isLeaderOrAbove()) {   // 서버에서 직급 확인 (사원은 403)
			throw new ForbiddenException("leader or above required: userId=" + (me == null ? null : me.getId()));
		}
		String q = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
		Page<AppUser> found = members.search(q, PageRequest.of(page, size));
		Map<Long, String> phones = profiles.findAllById(found.getContent().stream().map(AppUser::getId).toList())
				.stream()
				.filter(p -> p.getPhone() != null)
				.collect(Collectors.toMap(UserProfile::getUserId, UserProfile::getPhone));
		// === [VULN 5-2] guideline:5-2 | owner:P3 | START ===
		if (vulnToggle.on("5-2")) {   // 🔴 INSECURE: 내부 userId, 전체 이메일, 전체 연락처 노출
			return PageResponse.of(found, u -> OpsMemberDebugResponse.of(u, phones.get(u.getId())));
		}
		return PageResponse.of(found, u -> OpsMemberResponse.of(u, phones.get(u.getId())));   // 🟢 SECURE: 마스킹
		// === [VULN 5-2] END ===
	}
}
// === [FEAT members] END ===
