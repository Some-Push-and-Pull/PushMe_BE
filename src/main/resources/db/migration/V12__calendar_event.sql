-- 소유: P2
-- 캘린더 (API 78~82, 기능 확장). 공개 범위는 PRIVATE(나만) 또는 TEAM(로그인한 모든 사용자).
-- 연결 문서는 선택이고, 문서를 지우면 일정은 남기고 연결만 끊는다. 기존 document 테이블에 마감일 칸을 추가하지 않는다.
CREATE TABLE calendar_event (
	id          BIGINT       NOT NULL AUTO_INCREMENT,
	owner_id    BIGINT       NOT NULL,
	title       VARCHAR(100) NOT NULL,
	start_at    DATETIME     NOT NULL,
	end_at      DATETIME     NOT NULL,
	visibility  VARCHAR(10)  NOT NULL,
	document_id BIGINT       NULL,
	created_at  DATETIME     NOT NULL,
	PRIMARY KEY (id),
	CONSTRAINT fk_calendar_event_owner FOREIGN KEY (owner_id) REFERENCES app_user (id) ON DELETE RESTRICT,
	CONSTRAINT fk_calendar_event_document FOREIGN KEY (document_id) REFERENCES document (id) ON DELETE SET NULL,
	CONSTRAINT ck_calendar_event_visibility CHECK (visibility IN ('PRIVATE', 'TEAM')),
	CONSTRAINT ck_calendar_event_period CHECK (end_at >= start_at),
	INDEX idx_calendar_event_owner_start (owner_id, start_at),
	INDEX idx_calendar_event_visibility_start (visibility, start_at),
	INDEX idx_calendar_event_document (document_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
