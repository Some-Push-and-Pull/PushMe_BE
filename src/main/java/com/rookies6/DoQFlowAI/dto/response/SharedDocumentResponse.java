// 소유: P2
package com.rookies6.DoQFlowAI.dto.response;

import java.time.LocalDateTime;

/** 공유 링크 공개 보기 < API 63 >. 문서 이름과 최신 READY 버전 본문만 내린다 */
public record SharedDocumentResponse(String documentName, int versionNo, String content, LocalDateTime expiresAt) {
}
