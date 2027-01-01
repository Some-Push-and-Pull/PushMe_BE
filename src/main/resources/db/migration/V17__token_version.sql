-- Access Token 버전(4-2). 로그인, 로그아웃, 비밀번호 변경, 임시 비밀번호 발급, 정지 때 1 올라간다
ALTER TABLE app_user ADD COLUMN token_version INT NOT NULL DEFAULT 0;
