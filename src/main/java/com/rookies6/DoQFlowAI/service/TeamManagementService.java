package com.rookies6.DoQFlowAI.service;

import com.rookies6.DoQFlowAI.dto.request.DocumentListRequest;
import com.rookies6.DoQFlowAI.dto.response.DocumentSummaryResponse;
import com.rookies6.DoQFlowAI.dto.response.PageResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.repository.DocumentRepository;
import com.rookies6.DoQFlowAI.security.AccessPolicy;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TeamManagementService {
	private final AccessPolicy access;
	private final DocumentRepository documents;
	public PageResponse<DocumentSummaryResponse> list(AppUser me, DocumentListRequest request) {
		access.registerOrThrow(me.getId()); // DB의 현재 직급으로 확인한다.
		return PageResponse.of(documents.findByUploadedById(me.getId(), request.toPageable()),
				document -> DocumentSummaryResponse.of(document, me.getId()));
	}

	// === [VULN 3-4] guideline:3-4 | owner:LEAD | START ===
	/** 🔴 INSECURE: 토글 on 전용. 직급 확인 없이 전체 문서를 돌려준다 (/admin/documents). */
	public PageResponse<DocumentSummaryResponse> listAllUnsafe(AppUser me, DocumentListRequest request) {
		return PageResponse.of(documents.findAll(request.toPageable()),
				document -> DocumentSummaryResponse.of(document, me.getId()));
	}
	// === [VULN 3-4] END ===
}
