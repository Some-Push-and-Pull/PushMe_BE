-- V14__comment_updated_at.sql
-- 게시판 댓글, 문서 댓글 수정 시각 (PUSHME.md 2차 확장 5단계)
-- NULL = 수정한 적 없음
ALTER TABLE board_comment    ADD COLUMN updated_at DATETIME NULL AFTER created_at;
ALTER TABLE document_comment ADD COLUMN updated_at DATETIME NULL AFTER created_at;
