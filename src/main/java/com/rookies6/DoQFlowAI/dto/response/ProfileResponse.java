// 소유: P1 본영
package com.rookies6.DoQFlowAI.dto.response;

import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.UserProfile;

/**
 * 내 프로필 < API 28, 29, 30 > — { name, email, rankLevel, phone, bio, hasImage }
 * 본인 화면이라 이메일 전체를 보여준다. 이미지 파일 이름이나 저장 경로는 내보내지 않는다.
 */
public record ProfileResponse(
		String name,
		String email,
		int rankLevel,
		String phone,
		String bio,
		boolean hasImage
) {
	public static ProfileResponse of(AppUser user, UserProfile profile) {
		return new ProfileResponse(user.getName(), user.getEmail(), user.getRankLevel(),
				profile == null ? null : profile.getPhone(),
				profile == null ? null : profile.getBio(),
				profile != null && profile.hasImage());
	}
}
