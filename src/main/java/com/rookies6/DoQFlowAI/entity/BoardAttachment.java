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
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "board_attachment")
public class BoardAttachment extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "post_id", nullable = false)
	private BoardPost post;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "uploaded_by", nullable = false)
	private AppUser uploadedBy;

	@Column(nullable = false, length = 255)
	private String originalFilename;

	@Column(nullable = false, unique = true, length = 100)
	private String storedFilename;

	@Column(nullable = false, length = 100)
	private String mimeType;

	@Column(nullable = false)
	private long fileSize;

	@Builder
	private BoardAttachment(
			BoardPost post,
			AppUser uploadedBy,
			String originalFilename,
			String storedFilename,
			String mimeType,
			long fileSize) {
		this.post = post;
		this.uploadedBy = uploadedBy;
		this.originalFilename = originalFilename;
		this.storedFilename = storedFilename;
		this.mimeType = mimeType;
		this.fileSize = fileSize;
	}
}
