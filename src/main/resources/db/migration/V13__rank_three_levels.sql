-- V13__rank_three_levels.sql
-- 직급 3단계 통합: 사원(1) < 팀장(2) < 관리자(3)
-- 1) 규칙 변경: rank_level 1~2 허용 → 1~3 허용
ALTER TABLE app_user DROP CONSTRAINT ck_app_user_rank_level;
ALTER TABLE app_user ADD CONSTRAINT ck_app_user_rank_level CHECK (rank_level BETWEEN 1 AND 3);
-- 2) 값 이동: 전용 관리자 계정을 직급 3으로
UPDATE app_user SET rank_level = 3 WHERE role = 'ADMIN';
-- role 칸과 ck_app_user_role 제약은 남긴다
