// 소유: P2
package com.rookies6.DoQFlowAI.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/** 문서 일괄 업로드 응답 < API 59 >. 파일마다 성공이면 documentId, 실패면 사유 메시지 */
public record BulkUploadResponse(List<Item> results) {

	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record Item(String filename, boolean success, Long documentId, String message) {

		public static Item ok(String filename, Long documentId) {
			return new Item(filename, true, documentId, null);
		}

		public static Item fail(String filename, String message) {
			return new Item(filename, false, null, message);
		}
	}
}
