// 소유: P1 본영
package com.rookies6.DoQFlowAI.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 비밀번호 초기화 요청 < API 33~35 >
 * 요청 시각은 requested_at(DocumentPermission.granted_at과 같은 방식). 처리하면 handled_by, handled_at이 채워진다.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "password_reset_request")
public class PasswordResetRequest {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private AppUser user;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private PasswordResetStatus status;

	@Column(nullable = false, updatable = false)
	private LocalDateTime requestedAt;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "handled_by")
	private AppUser handledBy;

	private LocalDateTime handledAt;

	private PasswordResetRequest(AppUser user) {
		this.user = user;
		this.status = PasswordResetStatus.PENDING;
	}

	public static PasswordResetRequest of(AppUser user) {
		return new PasswordResetRequest(user);
	}

	@PrePersist
	protected void onCreate() {
		requestedAt = LocalDateTime.now();
	}

	public boolean isPending() {
		return status == PasswordResetStatus.PENDING;
	}

	public void approve(AppUser admin) {
		handle(admin, PasswordResetStatus.APPROVED);
	}

	public void reject(AppUser admin) {
		handle(admin, PasswordResetStatus.REJECTED);
	}

	private void handle(AppUser admin, PasswordResetStatus next) {
		this.status = next;
		this.handledBy = admin;
		this.handledAt = LocalDateTime.now();
	}
}
