// 소유: P2 승혁
package com.rookies6.DoQFlowAI.controller;

import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;

/**
 * 저장된 이미지 Content-Type을 응답 헤더로 바꾼다.
 * 2-1 ON에서 올린 이미지는 브라우저가 보낸 값이 그대로 저장되므로 형식이 깨진 값이 올 수 있다.
 * 형식이 깨졌으면 application/octet-stream으로 내려 500을 막는다. 형식이 맞는 값은 그대로 쓰므로 2-1 PoC는 유지된다
 */
final class StoredMediaType {

	private StoredMediaType() {
	}

	static MediaType of(String stored) {
		try {
			return MediaType.parseMediaType(stored);
		} catch (InvalidMediaTypeException e) {
			return MediaType.APPLICATION_OCTET_STREAM;
		}
	}
}
