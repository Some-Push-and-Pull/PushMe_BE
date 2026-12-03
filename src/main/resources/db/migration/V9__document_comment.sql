-- 소유: P2
-- 문서 댓글과 멘션 (API 53~56, 기능 확장). 문서를 지우면 댓글과 멘션도 함께 지운다.
-- 본문은 1000자 상한(서비스에서도 확인). 멘션은 댓글 하나에 같은 사람 한 번만.
CREATE TABLE document_comment (
	id          BIGINT        NOT NULL AUTO_INCREMENT,
	document_id BIGINT        NOT NULL,
	author_id   BIGINT        NOT NULL,
	body        VARCHAR(1000) NOT NULL,
	created_at  DATETIME      NOT NULL,
	PRIMARY KEY (id),
	CONSTRAINT fk_document_comment_document FOREIGN KEY (document_id) REFERENCES document (id) ON DELETE CASCADE,
	CONSTRAINT fk_document_comment_author FOREIGN KEY (author_id) REFERENCES app_user (id) ON DELETE RESTRICT,
	INDEX idx_document_comment_document_created (document_id, created_at),
	INDEX idx_document_comment_author (author_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE comment_mention (
	id         BIGINT NOT NULL AUTO_INCREMENT,
	comment_id BIGINT NOT NULL,
	user_id    BIGINT NOT NULL,
	PRIMARY KEY (id),
	CONSTRAINT uk_comment_mention_comment_user UNIQUE (comment_id, user_id),
	CONSTRAINT fk_comment_mention_comment FOREIGN KEY (comment_id) REFERENCES document_comment (id) ON DELETE CASCADE,
	CONSTRAINT fk_comment_mention_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE RESTRICT,
	INDEX idx_comment_mention_user (user_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
