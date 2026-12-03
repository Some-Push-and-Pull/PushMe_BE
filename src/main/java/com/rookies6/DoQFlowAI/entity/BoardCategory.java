// 소유: P2
package com.rookies6.DoQFlowAI.entity;

import java.util.Locale;
import java.util.Optional;

public enum BoardCategory {
	NOTICE("notice"),
	ARCHIVE("archive"),
	QNA("qna");

	private final String pathValue;

	BoardCategory(String pathValue) {
		this.pathValue = pathValue;
	}

	public String getPathValue() {
		return pathValue;
	}

	public static Optional<BoardCategory> fromPath(String raw) {
		if (raw == null) {
			return Optional.empty();
		}
		String normalized = raw.toLowerCase(Locale.ROOT);
		for (BoardCategory category : values()) {
			if (category.pathValue.equals(normalized)) {
				return Optional.of(category);
			}
		}
		return Optional.empty();
	}
}
