package com.rookies6.DoQFlowAI.dto.response;

import com.rookies6.DoQFlowAI.entity.AppUser;
import java.time.LocalDateTime;

// 5-2 실습 전용, 엔티티 내부 필드를 그대로 노출 (id, passwordHash, 실패 횟수, 잠금 시각)
public record MeDebugResponse(
        Long id,
        String uuid,
        String email,
        String passwordHash,
        String name,
        int rankLevel,
        int failedLoginCount,
        LocalDateTime lockedUntil,
        LocalDateTime createdAt
) {
    public static MeDebugResponse of(AppUser u) {
        return new MeDebugResponse(u.getId(), u.getPublicId(), u.getEmail(), u.getPasswordHash(),
                u.getName(), u.getRankLevel(), u.getFailedLoginCount(), u.getLockedUntil(), u.getCreatedAt());
    }
}
