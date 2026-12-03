-- 카테고리 게시판 (API 66~75, 담당: P2)

CREATE TABLE board_post (
	id         BIGINT       NOT NULL AUTO_INCREMENT,
	category   VARCHAR(10)  NOT NULL,
	author_id  BIGINT       NOT NULL,
	title      VARCHAR(200) NOT NULL,
	content    LONGTEXT     NOT NULL,
	created_at DATETIME     NOT NULL,
	updated_at DATETIME     NOT NULL,
	PRIMARY KEY (id),
	CONSTRAINT fk_board_post_author FOREIGN KEY (author_id) REFERENCES app_user (id) ON DELETE RESTRICT,
	CONSTRAINT ck_board_post_category CHECK (category IN ('NOTICE', 'ARCHIVE', 'QNA')),
	INDEX idx_board_post_category_created (category, created_at),
	INDEX idx_board_post_author (author_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE board_comment (
	id         BIGINT   NOT NULL AUTO_INCREMENT,
	post_id    BIGINT   NOT NULL,
	author_id  BIGINT   NOT NULL,
	body       TEXT     NOT NULL,
	created_at DATETIME NOT NULL,
	PRIMARY KEY (id),
	CONSTRAINT fk_board_comment_post FOREIGN KEY (post_id) REFERENCES board_post (id) ON DELETE CASCADE,
	CONSTRAINT fk_board_comment_author FOREIGN KEY (author_id) REFERENCES app_user (id) ON DELETE RESTRICT,
	INDEX idx_board_comment_post_created (post_id, created_at),
	INDEX idx_board_comment_author (author_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE board_attachment (
	id               BIGINT       NOT NULL AUTO_INCREMENT,
	post_id          BIGINT       NOT NULL,
	uploaded_by      BIGINT       NOT NULL,
	original_filename VARCHAR(255) NOT NULL,
	stored_filename  VARCHAR(100) NOT NULL,
	mime_type        VARCHAR(100) NOT NULL,
	file_size        BIGINT       NOT NULL,
	created_at       DATETIME     NOT NULL,
	PRIMARY KEY (id),
	CONSTRAINT uk_board_attachment_stored_filename UNIQUE (stored_filename),
	CONSTRAINT fk_board_attachment_post FOREIGN KEY (post_id) REFERENCES board_post (id) ON DELETE CASCADE,
	CONSTRAINT fk_board_attachment_uploaded_by FOREIGN KEY (uploaded_by) REFERENCES app_user (id) ON DELETE RESTRICT,
	INDEX idx_board_attachment_post (post_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
