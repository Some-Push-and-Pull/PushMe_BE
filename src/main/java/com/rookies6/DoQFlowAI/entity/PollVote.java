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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 투표 기록 < API 51 >. 한 사람 한 표(uk_poll_vote_poll_user).
 * weight 는 안전 동작에서 항상 1. 득표수는 이 표에서 weight 합으로 매번 센다.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "poll_vote")
public class PollVote extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "poll_id", nullable = false)
	private Poll poll;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "option_id", nullable = false)
	private PollOption option;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private AppUser user;

	@Column(nullable = false)
	private int weight;

	private PollVote(Poll poll, PollOption option, AppUser user, int weight) {
		this.poll = poll;
		this.option = option;
		this.user = user;
		this.weight = weight;
	}

	/** 안전 동작: 한 표 */
	public static PollVote of(Poll poll, PollOption option, AppUser user) {
		return new PollVote(poll, option, user, 1);
	}

	/** 8-1 실습 전용: 요청의 가중치를 그대로 쓴다 */
	public static PollVote weighted(Poll poll, PollOption option, AppUser user, int weight) {
		return new PollVote(poll, option, user, weight);
	}
}
