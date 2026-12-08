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

/** 문서 댓글 (V9__document_comment.sql). 문서 삭제 시 DB CASCADE로 함께 지워진다 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "document_comment")
public class DocumentComment extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "document_id", nullable = false)
	private Document document;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "author_id", nullable = false)
	private AppUser author;

	@Column(nullable = false, length = 1000)
	private String body;

	// === [FEAT crud] owner:P3 | START ===
	/** 수정 시각 (V14). null이면 수정한 적 없음. 수정 메서드는 문서 댓글 수정 이슈에서 추가 */
	private LocalDateTime updatedAt;
	// === [FEAT crud] END ===

	@Builder
	private DocumentComment(Document document, AppUser author, String body) {
		this.document = document;
		this.author = author;
		this.body = body;
	}
}
