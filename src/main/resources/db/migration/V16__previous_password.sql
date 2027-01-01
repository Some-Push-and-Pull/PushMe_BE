-- 직전 비밀번호 재사용 금지(3-1). 해시만 저장한다
ALTER TABLE app_user ADD COLUMN previous_password_hash CHAR(60) NULL AFTER password_hash;
