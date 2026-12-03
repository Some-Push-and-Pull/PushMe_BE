-- 소유: P4 현준
-- 투표 및 설문 (API 48~52, 기능 확장). 한 사람 한 표는 uk_poll_vote_poll_user 로 DB 에서 막는다.
-- 득표수는 칸으로 두지 않고 poll_vote 에서 매번 센다. weight 는 안전 동작에서 항상 1 (8-1 실습에서만 요청값 사용).
CREATE TABLE poll (
	id           BIGINT       NOT NULL AUTO_INCREMENT,
	author_id    BIGINT       NOT NULL,
	title        VARCHAR(100) NOT NULL,
	closes_at    DATETIME     NOT NULL,
	closed_early TINYINT(1)   NOT NULL DEFAULT 0,
	created_at   DATETIME     NOT NULL,
	PRIMARY KEY (id),
	CONSTRAINT fk_poll_author FOREIGN KEY (author_id) REFERENCES app_user (id) ON DELETE RESTRICT,
	INDEX idx_poll_closes_at (closes_at),
	INDEX idx_poll_author (author_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE poll_option (
	id         BIGINT      NOT NULL AUTO_INCREMENT,
	poll_id    BIGINT      NOT NULL,
	label      VARCHAR(50) NOT NULL,
	sort_order INT         NOT NULL,
	PRIMARY KEY (id),
	CONSTRAINT fk_poll_option_poll FOREIGN KEY (poll_id) REFERENCES poll (id) ON DELETE CASCADE,
	CONSTRAINT uk_poll_option_poll_label UNIQUE (poll_id, label),
	INDEX idx_poll_option_poll_order (poll_id, sort_order)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE poll_vote (
	id         BIGINT   NOT NULL AUTO_INCREMENT,
	poll_id    BIGINT   NOT NULL,
	option_id  BIGINT   NOT NULL,
	user_id    BIGINT   NOT NULL,
	weight     INT      NOT NULL DEFAULT 1,
	created_at DATETIME NOT NULL,
	PRIMARY KEY (id),
	CONSTRAINT fk_poll_vote_poll FOREIGN KEY (poll_id) REFERENCES poll (id) ON DELETE CASCADE,
	CONSTRAINT fk_poll_vote_option FOREIGN KEY (option_id) REFERENCES poll_option (id) ON DELETE CASCADE,
	CONSTRAINT fk_poll_vote_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE RESTRICT,
	CONSTRAINT uk_poll_vote_poll_user UNIQUE (poll_id, user_id),
	CONSTRAINT ck_poll_vote_weight CHECK (weight >= 1),
	INDEX idx_poll_vote_option (option_id),
	INDEX idx_poll_vote_user (user_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
