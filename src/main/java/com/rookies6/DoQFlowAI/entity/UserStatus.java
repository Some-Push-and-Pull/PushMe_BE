// 소유: P1 본영
package com.rookies6.DoQFlowAI.entity;

/**
 * 계정 상태 (V4__user_status_role.sql)
 *
 * <p>ACTIVE만 로그인과 토큰 재발급이 된다.
 * WITHDRAWN은 본인 탈퇴, SUSPENDED는 관리자 정지다.
 */
public enum UserStatus {
	ACTIVE, WITHDRAWN, SUSPENDED
}
