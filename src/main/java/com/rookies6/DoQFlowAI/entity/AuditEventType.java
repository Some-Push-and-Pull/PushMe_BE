package com.rookies6.DoQFlowAI.entity;

/**
 * 감사 로그 이벤트 < v1.5 §2.7 >
 *
 * <p>팀 공용 enum이다. <b>상수 추가만 하고 기존 상수의 이름을 바꾸지 않는다.</b>
 * audit_log.event_type에 name() 문자열로 저장되므로, 이름을 바꾸면 이미 쌓인
 * 행과 매칭되지 않는다. 순서는 저장에 쓰이지 않으니 어디에 넣어도 무방하다.
 */
public enum AuditEventType {

    /** 인증 — AuthService (홍서연) */
    LOGIN_SUCCESS,
    LOGIN_FAILURE,

    /** 권한 거부 — EntryPoint·AccessDeniedHandler (홍서연) */
    UNAUTHORIZED,
    ACCESS_DENIED,

    /** 문서 — DocumentService (손인선) */
    DOCUMENT_CREATE,
    DOCUMENT_UPDATE,
    DOCUMENT_DELETE,

    /** 버전 — VersionService (손인선) */
    VERSION_UPLOAD,
    /** 업로드 거부 (권한·파일 검증). 실패 단계(reason)만 남기고 원본 파일명은 남기지 않는다 (DB 설계서 3.3) */
    VERSION_UPLOAD_FAILED,
    VERSION_DELETE,

    /** 열람 권한 — PermissionService·InvitationService (홍서연, 이슈 G·H) */
    PERMISSION_GRANT,
    PERMISSION_REVOKE,
    PERMISSION_ACCEPT,
    PERMISSION_REJECT,

    /** 질의응답 — ChatService (정세진). 문서 ID만 남기고 질문 원문은 기록하지 않는다 */
    CHAT_QUESTION,
    /** AI 답변의 근거가 검색 범위 밖이라 답변을 버림. 범위 밖 버전 ID만 남긴다 (DB 설계서 3.3) */
    SOURCE_CHECK_FAILED,

    // === [FEAT account] owner:P1 | START ===
    // 기능 확장 0일차 기반 PR에서 16개 기능 상수를 한 번에 추가한다. 이름은 바꾸지 않는다.
    // 임시 비밀번호, 쪽지와 댓글 본문, 토큰은 detail에 남기지 않는다.

    /** 계정 — 페어 A (P1 본영) */
    PROFILE_UPDATE,
    PASSWORD_CHANGE,
    ACCOUNT_WITHDRAW,

    /** 비밀번호 초기화(관리자 승인) — 페어 A (P1 본영) */
    PASSWORD_RESET_REQUEST,
    PASSWORD_RESET_APPROVE,
    PASSWORD_RESET_REJECT,

    /** 관리자 — 페어 A (P1 본영) */
    RANK_CHANGE,
    USER_SUSPEND,
    USER_REACTIVATE,
    USER_PASSWORD_RESET_ISSUE,
    OPS_CONTENT_DELETE,   // [FEAT cms] owner:P3 콘텐츠 관리 삭제 (detail에 type, 원래 작성자 id)
    ADMIN_CONTENT_OVERRIDE,   // [FEAT admin-content] owner:P3 관리자가 남의 콘텐츠 수정·삭제 (detail에 원래 작성자 id)

    /** 쪽지, 투표 — 페어 A (P1 본영) */
    MESSAGE_SEND,
    MESSAGE_DELETE,
    POLL_CREATE,
    POLL_VOTE,
    POLL_CLOSE,
    POLL_UPDATE,   // [FEAT crud] owner:P3
    POLL_DELETE,   // [FEAT crud] owner:P3

    /** 문서 댓글, 공유, 도구 — 페어 B (P2 예빈) */
    COMMENT_CREATE,
    COMMENT_DELETE,
    COMMENT_UPDATE,   // [FEAT crud] owner:P3 문서 댓글 수정
    SHARE_LINK_CREATE,
    SHARE_LINK_REVOKE,
    SHARE_LINK_ACCESS,
    DOCUMENT_BUNDLE_DOWNLOAD,
    DOCUMENT_BULK_UPLOAD,

    /** 게시판, 캘린더 — 페어 B (P2 예빈) */
    BOARD_POST_CREATE,
    BOARD_POST_UPDATE,
    BOARD_POST_DELETE,
    BOARD_COMMENT_DELETE,
    BOARD_COMMENT_UPDATE,   // [FEAT crud] owner:P3
    BOARD_ATTACHMENT_UPLOAD,
    CALENDAR_EVENT_DELETE
    // === [FEAT account] END ===
}