// 소유: P2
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
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "board_comment")
public class BoardComment extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "post_id", nullable = false)
	private BoardPost post;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "author_id", nullable = false)
	private AppUser author;

	@Column(nullable = false, columnDefinition = "TEXT")
	private String body;

	// === [FEAT crud] owner:P3 | START ===
	/** 수정 시각 (V14). null이면 수정한 적 없음 */
	private LocalDateTime updatedAt;
	// === [FEAT crud] END ===

	@Builder
	private BoardComment(BoardPost post, AppUser author, String body) {
		this.post = post;
		this.author = author;
		this.body = body;
	}

	// === [FEAT crud] owner:P3 | START ===
	/** 내용 수정. 수정 시각을 현재로 남긴다. 값 검사는 요청 DTO가 한다 */
	public void update(String body) {
		this.body = body;
		this.updatedAt = LocalDateTime.now();
	}
	// === [FEAT crud] END ===
}
