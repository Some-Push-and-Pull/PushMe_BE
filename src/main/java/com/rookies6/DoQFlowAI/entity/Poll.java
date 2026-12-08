// 소유: P4 현준
package com.rookies6.DoQFlowAI.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 투표 < API 48~52 > (V8__poll.sql)
 * 마감 여부는 서버 시각으로만 판정한다. 작성자가 지금 마감하면 closedEarly 가 켜진다.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "poll")
public class Poll extends BaseTimeEntity {

	public static final int TITLE_MAX = 100;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "author_id", nullable = false)
	private AppUser author;

	@Column(nullable = false, length = TITLE_MAX)
	private String title;

	@Column(nullable = false)
	private LocalDateTime closesAt;

	@Column(nullable = false)
	private boolean closedEarly;

	private Poll(AppUser author, String title, LocalDateTime closesAt) {
		this.author = author;
		this.title = title;
		this.closesAt = closesAt;
	}

	public static Poll of(AppUser author, String title, LocalDateTime closesAt) {
		return new Poll(author, title, closesAt);
	}

	public boolean isAuthoredBy(Long userId) {
		return Objects.equals(author.getId(), userId);
	}

	/** 일찍 마감했거나 마감 시각이 지났으면 마감 */
	public boolean isClosed(LocalDateTime now) {
		return closedEarly || !closesAt.isAfter(now);
	}

	/** 작성자의 지금 마감 */
	public void closeNow() {
		this.closedEarly = true;
	}

	// === [FEAT crud] owner:P3 | START ===
	/**
	 * 제목, 마감 시각 수정. null이면 그대로 둔다. 값 검사는 서비스가 한다.
	 * 마감 시각을 바꾸면 일찍 마감 표시를 지운다 (마감 여부를 새 마감 시각으로만 판정).
	 */
	public void update(String title, LocalDateTime closesAt) {
		if (title != null) {
			this.title = title;
		}
		if (closesAt != null) {
			this.closesAt = closesAt;
			this.closedEarly = false;
		}
	}
	// === [FEAT crud] END ===
}
