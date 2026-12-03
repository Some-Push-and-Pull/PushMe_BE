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
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 투표 선택지 < API 48~52 >. 같은 투표 안에서 문구는 겹치지 않는다(uk_poll_option_poll_label) */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "poll_option")
public class PollOption {

	public static final int LABEL_MAX = 50;
	public static final int MIN_COUNT = 2;
	public static final int MAX_COUNT = 10;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "poll_id", nullable = false)
	private Poll poll;

	@Column(nullable = false, length = LABEL_MAX)
	private String label;

	@Column(nullable = false)
	private int sortOrder;

	private PollOption(Poll poll, String label, int sortOrder) {
		this.poll = poll;
		this.label = label;
		this.sortOrder = sortOrder;
	}

	public static PollOption of(Poll poll, String label, int sortOrder) {
		return new PollOption(poll, label, sortOrder);
	}

	/** 이 선택지가 그 투표에 속하는지 (1-3 안전 동작의 판정) */
	public boolean belongsTo(Long pollId) {
		return Objects.equals(poll.getId(), pollId);
	}
}
