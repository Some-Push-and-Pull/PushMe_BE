// 소유: P2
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
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 캘린더 일정 (V12__calendar_event.sql). 등록자는 서버가 로그인 사용자로 정한다 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "calendar_event")
public class CalendarEvent extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "owner_id", nullable = false)
	private AppUser owner;

	@Column(nullable = false, length = 100)
	private String title;

	@Column(nullable = false)
	private LocalDateTime startAt;

	@Column(nullable = false)
	private LocalDateTime endAt;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private CalendarVisibility visibility;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "document_id")
	private Document document;

	@Builder
	private CalendarEvent(AppUser owner, String title, LocalDateTime startAt, LocalDateTime endAt,
			CalendarVisibility visibility, Document document) {
		this.owner = owner;
		this.title = title;
		this.startAt = startAt;
		this.endAt = endAt;
		this.visibility = visibility;
		this.document = document;
	}

	public void update(String title, LocalDateTime startAt, LocalDateTime endAt,
			CalendarVisibility visibility, Document document) {
		this.title = title;
		this.startAt = startAt;
		this.endAt = endAt;
		this.visibility = visibility;
		this.document = document;
	}

	public boolean isOwnedBy(Long userId) {
		return owner != null && userId != null && userId.equals(owner.getId());
	}

	public boolean isVisibleTo(Long userId) {
		return visibility == CalendarVisibility.TEAM || isOwnedBy(userId);
	}
}
