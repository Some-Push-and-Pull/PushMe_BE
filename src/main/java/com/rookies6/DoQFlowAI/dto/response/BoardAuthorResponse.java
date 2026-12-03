// 소유: P2
package com.rookies6.DoQFlowAI.dto.response;

import com.rookies6.DoQFlowAI.entity.AppUser;

public record BoardAuthorResponse(
		Long id,
		String name,
		int rankLevel
) {
	public static BoardAuthorResponse from(AppUser user) {
		if (user == null) {
			return null;
		}
		return new BoardAuthorResponse(
				user.getId(),
				user.getName(),
				user.getRankLevel()
		);
	}
}
