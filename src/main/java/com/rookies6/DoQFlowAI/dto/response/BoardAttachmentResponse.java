// 소유: P2
package com.rookies6.DoQFlowAI.dto.response;

import com.rookies6.DoQFlowAI.entity.BoardAttachment;
import java.time.LocalDateTime;

public record BoardAttachmentResponse(
		Long id,
		String originalFilename,
		String mimeType,
		long fileSize,
		BoardAuthorResponse uploadedBy,
		LocalDateTime createdAt
) {
	public static BoardAttachmentResponse from(BoardAttachment attachment) {
		return new BoardAttachmentResponse(
				attachment.getId(),
				attachment.getOriginalFilename(),
				attachment.getMimeType(),
				attachment.getFileSize(),
				BoardAuthorResponse.from(attachment.getUploadedBy()),
				attachment.getCreatedAt()
		);
	}
}
