// 소유: P1 본영
package com.rookies6.DoQFlowAI.entity;

import java.util.List;

/** 초기화 요청 목록 필터 < API 34 > — PENDING(대기) 또는 HANDLED(승인 및 거절) */
public enum PasswordResetFilter {
	PENDING(List.of(PasswordResetStatus.PENDING)),
	HANDLED(List.of(PasswordResetStatus.APPROVED, PasswordResetStatus.REJECTED));

	private final List<PasswordResetStatus> statuses;

	PasswordResetFilter(List<PasswordResetStatus> statuses) {
		this.statuses = statuses;
	}

	public List<PasswordResetStatus> statuses() {
		return statuses;
	}
}
