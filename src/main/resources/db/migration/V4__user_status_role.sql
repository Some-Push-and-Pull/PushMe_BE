-- 소유: P1 본영
-- 계정 상태와 역할 (기능 확장 0일차 기반)
-- status: ACTIVE(정상), WITHDRAWN(본인 탈퇴), SUSPENDED(관리자 정지)
--   탈퇴는 행을 지우지 않고 상태만 바꾼다. 문서 등 하위 데이터의 사용자 FK가 RESTRICT라서다.
-- role: USER(일반 사용자), ADMIN(전용 관리자 계정)
--   직급(rank_level)과 다르다. 팀장 기능은 직급으로, 관리자 기능은 역할로 판정한다.
--   관리자 계정은 lab에서 LabAdminInitializer가 만들고, AWS는 배포 담당이 직접 넣는다.
-- 기존 행은 DEFAULT로 전부 ACTIVE, USER가 된다.

ALTER TABLE app_user
    ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' AFTER locked_until,
    ADD COLUMN role   VARCHAR(10) NOT NULL DEFAULT 'USER'   AFTER status;

ALTER TABLE app_user
    ADD CONSTRAINT ck_app_user_status CHECK (status IN ('ACTIVE', 'WITHDRAWN', 'SUSPENDED')),
    ADD CONSTRAINT ck_app_user_role   CHECK (role IN ('USER', 'ADMIN'));
