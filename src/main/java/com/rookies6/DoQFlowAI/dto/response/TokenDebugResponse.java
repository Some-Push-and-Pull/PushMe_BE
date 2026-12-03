package com.rookies6.DoQFlowAI.dto.response;

// 5-2 실습 전용, refreshToken을 응답 본문에 노출
public record TokenDebugResponse(
        String accessToken,
        String refreshToken,
        String name,
        int rankLevel,
        // === [FEAT account] owner:P1 | START ===
        // 5-2 ON에서도 화면이 관리자 모드를 고를 수 있게 role을 같이 내린다 (TokenResponse와 같은 필드)
        String role,
        // === [FEAT account] END ===
        // === [FEAT password] owner:P1 | START ===
        boolean mustChangePassword
        // === [FEAT password] END ===
) {
    public static TokenDebugResponse of(TokenResponse t) {
        return new TokenDebugResponse(t.accessToken(), t.refreshToken(), t.name(), t.rankLevel(), t.role(),
                t.mustChangePassword());
    }
}
