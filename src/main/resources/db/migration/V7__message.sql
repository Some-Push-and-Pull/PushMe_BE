-- 소유: P4 현준
-- 쪽지 (API 43~47, 기능 확장). 보낸 사람과 받은 사람이 각자 지울 수 있어 삭제 표시를 따로 둔다.
-- 본문은 1000자 상한(서비스에서도 확인). read_at 은 받은 사람이 처음 열 때 채운다.
CREATE TABLE message (
	id                  BIGINT        NOT NULL AUTO_INCREMENT,
	sender_id           BIGINT        NOT NULL,
	receiver_id         BIGINT        NOT NULL,
	body                VARCHAR(1000) NOT NULL,
	read_at             DATETIME      NULL,
	deleted_by_sender   TINYINT(1)    NOT NULL DEFAULT 0,
	deleted_by_receiver TINYINT(1)    NOT NULL DEFAULT 0,
	created_at          DATETIME      NOT NULL,
	PRIMARY KEY (id),
	CONSTRAINT fk_message_sender FOREIGN KEY (sender_id) REFERENCES app_user (id) ON DELETE RESTRICT,
	CONSTRAINT fk_message_receiver FOREIGN KEY (receiver_id) REFERENCES app_user (id) ON DELETE RESTRICT,
	INDEX idx_message_receiver_created (receiver_id, deleted_by_receiver, created_at),
	INDEX idx_message_sender_created (sender_id, deleted_by_sender, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
