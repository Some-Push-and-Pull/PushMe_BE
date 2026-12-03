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
 * 쪽지 < API 43~47 > (V7__message.sql)
 * 보낸 사람과 받은 사람만 볼 수 있고, 각자 지우면 자기 쪽지함에서만 사라진다.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "message")
public class Message extends BaseTimeEntity {

	public static final int BODY_MAX = 1000;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "sender_id", nullable = false)
	private AppUser sender;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "receiver_id", nullable = false)
	private AppUser receiver;

	@Column(nullable = false, length = BODY_MAX)
	private String body;

	private LocalDateTime readAt;

	@Column(nullable = false)
	private boolean deletedBySender;

	@Column(nullable = false)
	private boolean deletedByReceiver;

	private Message(AppUser sender, AppUser receiver, String body) {
		this.sender = sender;
		this.receiver = receiver;
		this.body = body;
	}

	public static Message of(AppUser sender, AppUser receiver, String body) {
		return new Message(sender, receiver, body);
	}

	public boolean isSentBy(Long userId) {
		return Objects.equals(sender.getId(), userId);
	}

	public boolean isReceivedBy(Long userId) {
		return Objects.equals(receiver.getId(), userId);
	}

	/** 그 사용자의 쪽지함에 아직 남아 있는지 (보낸 사람, 받은 사람 외에는 항상 false) */
	public boolean isVisibleTo(Long userId) {
		return (isSentBy(userId) && !deletedBySender) || (isReceivedBy(userId) && !deletedByReceiver);
	}

	/** 받은 사람이 처음 열 때만 읽은 시각을 채운다 */
	public void markReadBy(Long userId) {
		if (isReceivedBy(userId) && readAt == null) {
			readAt = LocalDateTime.now();
		}
	}

	/** 그 사용자의 쪽지함에서만 지운다. 상대 쪽지함에는 남는다 */
	public void deleteFor(Long userId) {
		if (isSentBy(userId)) {
			deletedBySender = true;
		}
		if (isReceivedBy(userId)) {
			deletedByReceiver = true;
		}
	}
}
