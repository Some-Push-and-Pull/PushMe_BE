// 소유: P2
package com.rookies6.DoQFlowAI.controller;

import com.rookies6.DoQFlowAI.dto.request.ShareLinkCreateRequest;
import com.rookies6.DoQFlowAI.dto.response.ApiResponse;
import com.rookies6.DoQFlowAI.dto.response.ShareLinkCreateResponse;
import com.rookies6.DoQFlowAI.dto.response.ShareLinkResponse;
import com.rookies6.DoQFlowAI.dto.response.SharedDocumentResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.repository.AppUserRepository;
import com.rookies6.DoQFlowAI.security.CurrentUser;
import com.rookies6.DoQFlowAI.service.ShareLinkService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 공유 링크 < API 60~63 > */
@RestController
@RequiredArgsConstructor
public class ShareLinkController {

	private final ShareLinkService shareLinkService;
	// === [FEAT share-login] owner:P3 | START ===
	private final AppUserRepository users;
	// === [FEAT share-login] END ===

	/** < API 60 > 공유 링크 만들기 — 문서 열람자만. { expiresInDays: 1|7|30 }. 201 */
	@PostMapping("/documents/{documentId}/share-links")
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<ShareLinkCreateResponse> create(
			@CurrentUser AppUser me,
			@PathVariable Long documentId,
			@Valid @RequestBody ShareLinkCreateRequest request) {
		return ApiResponse.ok(shareLinkService.create(me, documentId, request));
	}

	/** < API 61 > 내가 만든 공유 링크 목록 — 토큰은 내리지 않음 */
	@GetMapping("/documents/{documentId}/share-links")
	public ApiResponse<List<ShareLinkResponse>> list(@CurrentUser AppUser me, @PathVariable Long documentId) {
		return ApiResponse.ok(shareLinkService.list(me, documentId));
	}

	/** < API 62 > 공유 링크 회수 — 만든 사람만, 아니면 404. 204 */
	@DeleteMapping("/documents/{documentId}/share-links/{shareLinkId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void revoke(@CurrentUser AppUser me, @PathVariable Long documentId, @PathVariable Long shareLinkId) {
		shareLinkService.revoke(me, documentId, shareLinkId);
	}

	/**
	 * < API 63 > 공유 링크로 문서 보기 — 로그인한 활성 계정만(🟢 OFF, 비로그인은 SecurityConfig에서 401).
	 * 4-4 ON이면 로그인 없이 열린다(🔴). 없음, 만료, 회수는 모두 404.
	 * 열람자는 선택적으로 받는다. 비로그인(4-4 ON)이면 null로 넘겨 감사 로그 열람자가 비어 있다.
	 */
	@GetMapping("/share/{token}")
	public ApiResponse<SharedDocumentResponse> view(@PathVariable String token, Authentication authentication) {
		return ApiResponse.ok(shareLinkService.view(viewerOrNull(authentication), token));
	}

	// === [FEAT share-login] owner:P3 | START ===
	/** 로그인한 사용자면 DB에서 읽어 돌려주고, 익명이면 null. principal 이름은 publicId(UUID)다 */
	private AppUser viewerOrNull(Authentication authentication) {
		if (authentication == null || !authentication.isAuthenticated()
				|| authentication instanceof AnonymousAuthenticationToken) {
			return null;
		}
		return users.findByPublicId(authentication.getName()).orElse(null);
	}
	// === [FEAT share-login] END ===
}
