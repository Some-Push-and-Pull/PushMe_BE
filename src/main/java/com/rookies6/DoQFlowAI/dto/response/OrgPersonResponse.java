// 소유: P2 승혁
package com.rookies6.DoQFlowAI.dto.response;

import com.rookies6.DoQFlowAI.entity.AppUser;

/**
 * 조직도 사람 항목 < 명세 v2.19 4.4 > { uuid, name, rankLevel, positionTitle, leader, hasImage, canMessage }
 * 이메일과 내부 id는 넣지 않는다. canMessage는 본인이 아니고 활성이며 관리자가 아닐 때 true (쪽지 보내기 규칙과 같음)
 */
public record OrgPersonResponse(
		String uuid,
		String name,
		int rankLevel,
		String positionTitle,
		boolean leader,
		boolean hasImage,
		boolean canMessage
) {
	public static OrgPersonResponse of(AppUser u, String positionTitle, boolean leader, boolean hasImage, AppUser me) {
		boolean canMessage = !u.getId().equals(me.getId()) && u.isActive() && !u.isAdmin();
		return new OrgPersonResponse(u.getPublicId(), u.getName(), u.getRankLevel(), positionTitle, leader, hasImage, canMessage);
	}
}
