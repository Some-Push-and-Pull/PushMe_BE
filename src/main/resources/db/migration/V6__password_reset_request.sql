-- 소유: P1 본영
-- 비밀번호 초기화 요청과 관리자 승인 (기능 확장 v2, 메일 대신 관리자 승인 방식)
-- must_change_password: 관리자가 발급한 임시 비밀번호로 로그인한 계정. 비밀번호를 바꾸면 0으로 돌아간다.
--   화면 안내용 표시다. 서버는 이 값으로 요청을 막지 않는다(CurrentUserResolver 수정 금지 원칙).
ALTER TABLE app_user
    ADD COLUMN must_change_password TINYINT(1) NOT NULL DEFAULT 0 AFTER role;

-- 같은 사용자의 PENDING 요청은 1건만 둔다(서비스에서 확인). 처리한 관리자와 시각은 handled_by, handled_at.
CREATE TABLE password_reset_request (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    user_id      BIGINT      NOT NULL,
    status       VARCHAR(10) NOT NULL DEFAULT 'PENDING',
    requested_at DATETIME    NOT NULL,
    handled_by   BIGINT      NULL,
    handled_at   DATETIME    NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_password_reset_request_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE RESTRICT,
    CONSTRAINT fk_password_reset_request_handled_by FOREIGN KEY (handled_by) REFERENCES app_user (id) ON DELETE RESTRICT,
    CONSTRAINT ck_password_reset_request_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    INDEX idx_password_reset_request_status (status, requested_at),
    INDEX idx_password_reset_request_user_status (user_id, status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
