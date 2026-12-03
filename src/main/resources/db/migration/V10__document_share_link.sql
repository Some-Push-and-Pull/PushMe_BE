-- 소유: P2
-- 공유 링크 (API 60~63, 기능 확장). 토큰 원문은 저장하지 않고 SHA-256 해시만 둔다.
-- 문서를 지우면 링크도 함께 지운다. 회수는 행을 지우지 않고 revoked 표시만 바꾼다.
CREATE TABLE document_share_link (
	id          BIGINT      NOT NULL AUTO_INCREMENT,
	document_id BIGINT      NOT NULL,
	created_by  BIGINT      NOT NULL,
	token_hash  VARCHAR(64) NOT NULL,
	expires_at  DATETIME    NOT NULL,
	revoked     TINYINT(1)  NOT NULL DEFAULT 0,
	created_at  DATETIME    NOT NULL,
	PRIMARY KEY (id),
	CONSTRAINT uk_document_share_link_token_hash UNIQUE (token_hash),
	CONSTRAINT fk_document_share_link_document FOREIGN KEY (document_id) REFERENCES document (id) ON DELETE CASCADE,
	CONSTRAINT fk_document_share_link_created_by FOREIGN KEY (created_by) REFERENCES app_user (id) ON DELETE RESTRICT,
	INDEX idx_document_share_link_document_creator (document_id, created_by)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
