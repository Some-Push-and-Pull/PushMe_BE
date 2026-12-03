// 소유: P2
package com.rookies6.DoQFlowAI.controller;

import com.rookies6.DoQFlowAI.dto.response.ApiResponse;
import com.rookies6.DoQFlowAI.dto.response.BulkUploadResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.security.CurrentUser;
import com.rookies6.DoQFlowAI.service.DocumentBulkService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** 문서 일괄 업로드 < API 59 > — 팀장만(아니면 403). 파일 1~10개 또는 zip 1개, 파일마다 새 문서 */
@RestController
@RequiredArgsConstructor
public class DocumentBulkController {

	private final DocumentBulkService bulkService;

	/** < API 59 > multipart 필드 files. 201 { results: [{ filename, success, documentId?, message? }] } */
	@PostMapping(value = "/documents/bulk", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<BulkUploadResponse> upload(
			@CurrentUser AppUser me,
			@RequestParam(value = "files", required = false) List<MultipartFile> files) {
		return ApiResponse.ok(bulkService.upload(me, files == null ? List.of() : files));
	}
}
