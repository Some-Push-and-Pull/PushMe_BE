// 소유: P1 본영
package com.rookies6.DoQFlowAI.service;

import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.exception.ForbiddenException;
import org.springframework.stereotype.Component;

/**
 * 관리자(role = ADMIN) 확인 공통 코드 — 관리자 API는 전부 이걸 거친다
 *
 * <p>판정은 @CurrentUser로 받은 사용자, 즉 요청마다 DB에서 읽은 role로만 한다.
 * 토큰, 요청 본문, 화면 가드(AdminRoute)는 믿지 않는다. 직급(rank_level) 판정과 섞지 않는다.
 * 기존 AccessPolicy(직급 판정)는 수정하지 않고 따로 둔다.
 */
@Component
public class AdminGuard {

	public void requireAdmin(AppUser me) {
		if (me == null || !me.isAdmin()) {
			throw new ForbiddenException("admin role required: userId=" + (me == null ? null : me.getId()));
		}
	}
}
