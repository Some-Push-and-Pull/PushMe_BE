package com.rookies6.DoQFlowAI.dto.response;

// 5-2 실습 전용, refreshToken을 응답 본문에 노출
public record TokenDebugResponse(
        String accessToken,
        String refreshToken,
        String name,
        int rankLevel,
        // === [FEAT password] owner:P1 | START ===
        boolean mustChangePassword
        // === [FEAT password] END ===
) {
    public static TokenDebugResponse of(TokenResponse t) {
        return new TokenDebugResponse(t.accessToken(), t.refreshToken(), t.name(), t.rankLevel(),
                t.mustChangePassword());
    }
}
