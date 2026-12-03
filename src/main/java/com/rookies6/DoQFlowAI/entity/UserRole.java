// 소유: P1 본영
package com.rookies6.DoQFlowAI.entity;

/**
 * 시스템 역할 (V4__user_status_role.sql)
 *
 * <p>직급(rank_level: 사원, 팀장)과 다르다. 직급은 업무상 지위이고, 역할은 시스템 관리 권한이다.
 * ADMIN은 일반 사용자와 따로 있는 전용 관리자 계정이다. 팀장이나 사원에게 ADMIN을 붙이지 않는다.
 *
 * <p>역할은 JWT에 넣지 않는다. 관리자 판정은 요청마다 DB에서 읽은 사용자({@code @CurrentUser})로 한다.
 */
public enum UserRole {
	USER, ADMIN
}
