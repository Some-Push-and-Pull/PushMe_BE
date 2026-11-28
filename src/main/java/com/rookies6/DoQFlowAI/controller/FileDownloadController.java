package com.rookies6.DoQFlowAI.controller;

import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.security.CurrentUser;
import com.rookies6.DoQFlowAI.service.FileDownloadService;
import jakarta.validation.constraints.Min;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class FileDownloadController {
	private final FileDownloadService downloads;
	// === [VULN 2-2] guideline:2-2 | owner:LEAD | START ===
	private final VulnToggle vulnToggle;
	// === [VULN 2-2] END ===

	@GetMapping("/documents/{documentId}/versions/{versionNo}/download")
	public ResponseEntity<Resource> download(@CurrentUser AppUser me,
			@PathVariable @Min(1) Long documentId, @PathVariable @Min(1) int versionNo,
			// === [VULN 2-2] guideline:2-2 | owner:LEAD | START ===
			@RequestParam(name = "file", required = false) String file) {
		FileDownloadService.Download found;
		if (vulnToggle.on("2-2") && file != null) {   // 🔴 INSECURE
			// 요청 파라미터의 경로를 업로드 디렉터리에 그대로 이어붙여 내려준다 (경로 조작)
			// → ?file=../../etc/passwd, ?file=/app/app.jar, ?file=7/1/<storedFilename> (남의 문서 원본)
			found = downloads.downloadUnsafe(file);
		} else {                                      // 🟢 SECURE (원본 그대로): DB의 storedFilename과 열람 권한만 사용
			found = downloads.download(me, documentId, versionNo);
		}
		// === [VULN 2-2] END ===
		return ResponseEntity.ok()
				.contentType(MediaType.APPLICATION_OCTET_STREAM)
				.contentLength(found.size())
				.cacheControl(CacheControl.noStore())
				.header("X-Content-Type-Options", "nosniff")
				.header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
						.filename(found.filename(), StandardCharsets.UTF_8).build().toString())
				.body(found.resource());
	}
}
