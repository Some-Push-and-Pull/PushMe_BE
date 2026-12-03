// 소유: P2
package com.rookies6.DoQFlowAI.dto.response;

import com.rookies6.DoQFlowAI.entity.AppUser;

/** 멘션 후보. 작성 요청의 mentionUuids로 쓸 uuid와 화면 표시용 이름, 직급만 내린다 */
public record MentionCandidateResponse(String uuid, String name, int rankLevel) {

	public static MentionCandidateResponse from(AppUser user) {
		return new MentionCandidateResponse(user.getPublicId(), user.getName(), user.getRankLevel());
	}
}
