// === [FEAT cms] owner:P3 | START ===
package com.rookies6.DoQFlowAI.service;

import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;

/**
 * 운영 관리 > 콘텐츠 관리의 콘텐츠 종류 (경로 /ops/content/{type})
 *
 * <p>path는 API 경로 값, targetType은 감사 로그 대상 종류다.
 */
public enum OpsContentType {

	POSTS("posts", "BOARD_POST"),
	BOARD_COMMENTS("board-comments", "BOARD_COMMENT"),
	DOCUMENT_COMMENTS("document-comments", "DOCUMENT_COMMENT"),
	POLLS("polls", "POLL"),
	EVENTS("events", "CALENDAR_EVENT");

	private final String path;
	private final String targetType;

	OpsContentType(String path, String targetType) {
		this.path = path;
		this.targetType = targetType;
	}

	public String path() {
		return path;
	}

	public String targetType() {
		return targetType;
	}

	/** 경로 값으로 찾는다. 목록에 없는 값이면 400 */
	public static OpsContentType from(String path) {
		for (OpsContentType t : values()) {
			if (t.path.equals(path)) {
				return t;
			}
		}
		throw new BusinessException(ErrorCode.VALIDATION_ERROR, "unknown content type: " + path);
	}
}
// === [FEAT cms] END ===
