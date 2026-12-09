-- V15__org_chart.sql
-- 소유: P2 승혁
-- 조직도 (관리자 편집, 전원 조회). 사용자 FK는 기존 규칙대로 RESTRICT.
-- 조직 삭제는 서비스에서 하위 조직과 구성원이 없는지 먼저 확인한다.
SET SESSION lock_wait_timeout = 10;

CREATE TABLE IF NOT EXISTS org_unit (
	id         BIGINT      NOT NULL AUTO_INCREMENT,
	parent_id  BIGINT      NULL,
	name       VARCHAR(50) NOT NULL,
	sort_order INT         NOT NULL DEFAULT 0,
	created_at DATETIME    NOT NULL,
	updated_at DATETIME    NOT NULL,
	PRIMARY KEY (id),
	CONSTRAINT fk_org_unit_parent FOREIGN KEY (parent_id) REFERENCES org_unit (id) ON DELETE RESTRICT,
	INDEX idx_org_unit_parent_order (parent_id, sort_order)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS org_member (
	id             BIGINT      NOT NULL AUTO_INCREMENT,
	unit_id        BIGINT      NOT NULL,
	user_id        BIGINT      NOT NULL,
	position_title VARCHAR(30) NULL,
	is_leader      TINYINT(1)  NOT NULL DEFAULT 0,
	sort_order     INT         NOT NULL DEFAULT 0,
	created_at     DATETIME    NOT NULL,
	PRIMARY KEY (id),
	CONSTRAINT uk_org_member_unit_user UNIQUE (unit_id, user_id),
	CONSTRAINT fk_org_member_unit FOREIGN KEY (unit_id) REFERENCES org_unit (id) ON DELETE RESTRICT,
	CONSTRAINT fk_org_member_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE RESTRICT,
	INDEX idx_org_member_unit_order (unit_id, sort_order),
	INDEX idx_org_member_user (user_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
