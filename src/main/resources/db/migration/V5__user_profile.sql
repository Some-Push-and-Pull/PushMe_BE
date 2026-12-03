-- 소유: P1 본영
-- 내 프로필 (기능 확장 API 28~31). app_user는 건드리지 않고 1:1 테이블로 둔다.
-- image_filename은 서버가 정한 저장 이름(UUID.확장자). 사용자가 보낸 파일 이름은 저장하지 않는다.
-- image_content_type은 응답 Content-Type. 안전 분기는 파일 앞부분으로 판정한 image/png 또는 image/jpeg만 들어간다.
CREATE TABLE user_profile (
    user_id            BIGINT       NOT NULL,
    phone              VARCHAR(20)  NULL,
    bio                VARCHAR(200) NULL,
    image_filename     VARCHAR(100) NULL,
    image_content_type VARCHAR(100) NULL,
    updated_at         DATETIME     NOT NULL,
    PRIMARY KEY (user_id),
    CONSTRAINT fk_user_profile_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE RESTRICT
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
