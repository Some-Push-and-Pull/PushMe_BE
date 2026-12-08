// 소유: P2
package com.rookies6.DoQFlowAI.service;

import com.rookies6.DoQFlowAI.dto.request.ShareLinkCreateRequest;
import com.rookies6.DoQFlowAI.dto.response.ApiTime;
import com.rookies6.DoQFlowAI.dto.response.ShareLinkCreateResponse;
import com.rookies6.DoQFlowAI.dto.response.ShareLinkResponse;
import com.rookies6.DoQFlowAI.dto.response.SharedDocumentResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.AuditEventType;
import com.rookies6.DoQFlowAI.entity.AuditResult;
import com.rookies6.DoQFlowAI.entity.Document;
import com.rookies6.DoQFlowAI.entity.DocumentShareLink;
import com.rookies6.DoQFlowAI.entity.DocumentVersion;
import com.rookies6.DoQFlowAI.entity.VersionStatus;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.DocumentNotFoundException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.DocumentRepository;
import com.rookies6.DoQFlowAI.repository.DocumentShareLinkRepository;
import com.rookies6.DoQFlowAI.repository.DocumentVersionRepository;
import com.rookies6.DoQFlowAI.security.AccessPolicy;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 공유 링크 < API 60~63 >. 만들기, 목록, 회수는 문서 열람자만. 공개 보기는 로그인 없이 토큰으로 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ShareLinkService {

	private static final Set<Integer> ALLOWED_DAYS = Set.of(1, 7, 30);
	private static final int TOKEN_BYTES = 32;
	private static final int MAX_TOKEN_LENGTH = 100;
	private static final SecureRandom RANDOM = new SecureRandom();

	private final DocumentShareLinkRepository links;
	private final DocumentRepository documents;
	private final DocumentVersionRepository versions;
	private final AccessPolicy accessPolicy;
	private final AuditService auditService;
	private final VulnToggle vulnToggle;

	@Transactional
	public ShareLinkCreateResponse create(AppUser me, Long documentId, ShareLinkCreateRequest request) {
		Document document = documentForShare(me, documentId);
		if (request.expiresInDays() == null || !ALLOWED_DAYS.contains(request.expiresInDays())) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "만료 기간 오류: expiresInDays=" + request.expiresInDays());
		}

		String token = newToken(document);
		DocumentShareLink saved = links.save(DocumentShareLink.builder()
				.document(document)
				.createdBy(me)
				.tokenHash(hash(token))
				.expiresAt(LocalDateTime.now().plusDays(request.expiresInDays()))
				.build());

		auditService.log(
				AuditEventType.SHARE_LINK_CREATE,
				AuditResult.SUCCESS,
				me.getId(),
				"SHARE_LINK",
				saved.getId(),
				"documentId=" + documentId + ", days=" + request.expiresInDays()
		);

		return new ShareLinkCreateResponse(saved.getId(), token, ApiTime.toInstant(saved.getExpiresAt()));
	}

	public List<ShareLinkResponse> list(AppUser me, Long documentId) {
		accessPolicy.readOrNotFound(me.getId(), documentId);
		return links.findByDocumentIdAndCreatedByIdOrderByIdDesc(documentId, me.getId()).stream()
				.map(ShareLinkResponse::from)
				.toList();
	}

	@Transactional
	public void revoke(AppUser me, Long documentId, Long shareLinkId) {
		accessPolicy.readOrNotFound(me.getId(), documentId);
		DocumentShareLink link = links.findByIdAndDocumentId(shareLinkId, documentId)
				.filter(l -> (l.getCreatedBy() != null && me.getId().equals(l.getCreatedBy().getId())) || me.isAdmin())   // 만든 사람 또는 관리자
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND,
						"공유 링크 없음 또는 만든 사람 아님: shareLinkId=" + shareLinkId + ", userId=" + me.getId()));
		link.revoke();
		// === [FEAT admin-content] owner:P3 | START ===
		Long creatorId = link.getCreatedBy() != null ? link.getCreatedBy().getId() : null;
		if (!me.getId().equals(creatorId)) {   // 관리자가 남의 링크를 회수
			auditService.log(AuditEventType.ADMIN_CONTENT_OVERRIDE, AuditResult.SUCCESS, me.getId(), "SHARE_LINK",
					shareLinkId, "authorId=" + creatorId);
		}
		// === [FEAT admin-content] END ===

		auditService.log(
				AuditEventType.SHARE_LINK_REVOKE,
				AuditResult.SUCCESS,
				me.getId(),
				"SHARE_LINK",
				shareLinkId,
				"documentId=" + documentId
		);
	}

	/** 공유 링크 열람. viewerOrNull은 로그인한 열람자(4-4 ON 비로그인이면 null). 감사 로그에 열람자 id를 남긴다 */
	public SharedDocumentResponse view(AppUser viewerOrNull, String token) {
		if (token == null || token.isBlank() || token.length() > MAX_TOKEN_LENGTH) {
			throw notFound();
		}
		DocumentShareLink link = links.findByTokenHash(hash(token)).orElseThrow(this::notFound);
		assertUsable(link);

		Document document = link.getDocument();
		DocumentVersion latestReady = versions.findByDocumentIdOrderByVersionNo(document.getId()).stream()
				.filter(v -> v.getStatus() == VersionStatus.READY)
				.reduce((first, second) -> second)
				.orElseThrow(this::notFound);

		auditService.log(
				AuditEventType.SHARE_LINK_ACCESS,
				AuditResult.SUCCESS,
				viewerOrNull != null ? viewerOrNull.getId() : null,   // [FEAT share-login] owner:P3 누가 열었는지
				"SHARE_LINK",
				link.getId(),
				"documentId=" + document.getId()
		);

		return new SharedDocumentResponse(
				document.getName(),
				latestReady.getVersionNo(),
				latestReady.getContentText(),
				ApiTime.toInstant(link.getExpiresAt())
		);
	}

	private Document documentForShare(AppUser me, Long documentId) {
		// === [VULN 4-3] guideline:4-3 | owner:P2 | START ===
		if (vulnToggle.on("4-3")) {   // 🔴 INSECURE
			// 열람 권한 확인 생략, 문서 ID만 알면 볼 수 없는 문서에도 공유 링크 생성
			return documents.findById(documentId)
					.orElseThrow(() -> new DocumentNotFoundException(documentId));
		} else {                       // 🟢 SECURE
			return accessPolicy.readOrNotFound(me.getId(), documentId);
		}
		// === [VULN 4-3] END ===
	}

	private String newToken(Document document) {
		// === [VULN 4-2] guideline:4-2 | owner:P2 | START ===
		if (vulnToggle.on("4-2")) {   // 🔴 INSECURE
			// 문서 ID와 순번으로 만든 짧은 토큰, 다른 링크 주소를 추측 가능
			return document.getId() + "-" + (links.countByDocumentId(document.getId()) + 1);
		} else {                       // 🟢 SECURE
			byte[] bytes = new byte[TOKEN_BYTES];
			RANDOM.nextBytes(bytes);
			return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
		}
		// === [VULN 4-2] END ===
	}

	private void assertUsable(DocumentShareLink link) {
		// === [VULN 4-4] guideline:4-4 | owner:P2 | START ===
		if (vulnToggle.on("4-4")) {   // 🔴 INSECURE
			// 만료와 회수 확인 생략, 만료되거나 회수된 링크로도 문서 열람
			return;
		} else {                       // 🟢 SECURE
			if (!link.isUsableAt(LocalDateTime.now())) {
				throw notFound();
			}
		}
		// === [VULN 4-4] END ===
	}

	private BusinessException notFound() {
		return new BusinessException(ErrorCode.NOT_FOUND, "공유 링크 없음, 만료, 회수 또는 볼 버전 없음");
	}

	private static String hash(String token) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("SHA-256 not available", e);
		}
	}
}
