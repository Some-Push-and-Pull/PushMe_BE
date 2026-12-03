// 소유: P1 본영
package com.rookies6.DoQFlowAI.entity;

/** 비밀번호 초기화 요청 상태 (V6__password_reset_request.sql CHECK와 같은 값) */
public enum PasswordResetStatus {
	PENDING, APPROVED, REJECTED
}
