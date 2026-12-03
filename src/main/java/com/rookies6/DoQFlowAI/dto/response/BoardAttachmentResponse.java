// 소유: P2
package com.rookies6.DoQFlowAI.dto.response;

import com.rookies6.DoQFlowAI.entity.BoardAttachment;

public record BoardAttachmentResponse(
		Long attachmentId,
		String originalName,
		long size
) {
	public static BoardAttachmentResponse from(BoardAttachment attachment) {
		return new BoardAttachmentResponse(
				attachment.getId(),
				attachment.getOriginalFilename(),
				attachment.getFileSize()
		);
	}
}
