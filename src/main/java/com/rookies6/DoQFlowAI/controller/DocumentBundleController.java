// 소유: P2
package com.rookies6.DoQFlowAI.controller;

import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.security.CurrentUser;
import com.rookies6.DoQFlowAI.service.DocumentBundleService;
import com.rookies6.DoQFlowAI.service.DocumentBundleService.Bundle;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

/** 전체 버전 ZIP 내려받기 < API 58 > — 그 문서를 볼 수 있는 사람만, 권한 밖은 404 */
@RestController
@RequiredArgsConstructor
public class DocumentBundleController {

	private final DocumentBundleService bundleService;

	/** < API 58 > name은 영문, 숫자, 하이픈 1~50자만 파일명에 쓰고 아니면 무시 */
	@GetMapping("/documents/{documentId}/bundle")
	public ResponseEntity<StreamingResponseBody> bundle(
			@CurrentUser AppUser me,
			@PathVariable Long documentId,
			@RequestParam(required = false) String name,
			@RequestParam(required = false) String path) {
		Bundle bundle = bundleService.bundle(me, documentId, name, path);
		ContentDisposition disposition = ContentDisposition.attachment()
				.filename(bundle.filename(), StandardCharsets.UTF_8)
				.build();
		return ResponseEntity.ok()
				.contentType(MediaType.parseMediaType(bundle.contentType()))
				.header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
				.header("X-Content-Type-Options", "nosniff")
				.cacheControl(CacheControl.noStore())
				.body(bundle.body());
	}
}
