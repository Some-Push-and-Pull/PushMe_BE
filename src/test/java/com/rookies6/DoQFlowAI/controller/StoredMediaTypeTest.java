// 소유: P2 승혁
package com.rookies6.DoQFlowAI.controller;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/** 저장된 이미지 Content-Type 변환 — 2-1 ON 업로드의 깨진 값은 500 대신 octet-stream */
class StoredMediaTypeTest {

	@Test
	void validType_keptAsIs() {
		assertThat(StoredMediaType.of("image/png")).isEqualTo(MediaType.IMAGE_PNG);
		assertThat(StoredMediaType.of("text/html")).isEqualTo(MediaType.TEXT_HTML);
	}

	@Test
	void brokenOrEmpty_octetStream() {
		assertThat(StoredMediaType.of("not a type")).isEqualTo(MediaType.APPLICATION_OCTET_STREAM);
		assertThat(StoredMediaType.of("image/")).isEqualTo(MediaType.APPLICATION_OCTET_STREAM);
		assertThat(StoredMediaType.of("")).isEqualTo(MediaType.APPLICATION_OCTET_STREAM);
		assertThat(StoredMediaType.of(null)).isEqualTo(MediaType.APPLICATION_OCTET_STREAM);
	}
}
