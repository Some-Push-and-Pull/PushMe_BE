// 소유: P2
package com.rookies6.DoQFlowAI.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.rookies6.DoQFlowAI.dto.request.ShareLinkCreateRequest;
import com.rookies6.DoQFlowAI.dto.response.ShareLinkCreateResponse;
import com.rookies6.DoQFlowAI.dto.response.SharedDocumentResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.AuditEventType;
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
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

/** 공유 링크 단위 테스트 < API 60~63 > — 토글 OFF 기준 */
class ShareLinkServiceTest {

	private DocumentShareLinkRepository links;
	private DocumentVersionRepository versions;
	private AccessPolicy accessPolicy;
	private AuditService audit;
	private VulnToggle vulnToggle;
	private ShareLinkService service;
	private AppUser owner;
	private AppUser reader;
	private AppUser stranger;
	private Document document;

	@BeforeEach
	void setUp() {
		links = mock(DocumentShareLinkRepository.class);
		versions = mock(DocumentVersionRepository.class);
		accessPolicy = mock(AccessPolicy.class);
		service = new ShareLinkService(links, mock(DocumentRepository.class), versions, accessPolicy,
				audit = mock(AuditService.class), vulnToggle = mock(VulnToggle.class));

		owner = user(1L, "owner");
		reader = user(2L, "reader");
		stranger = user(3L, "stranger");
		document = Document.builder().name("공유 문서").description("설명").uploadedBy(owner).build();
		ReflectionTestUtils.setField(document, "id", 10L);
		when(accessPolicy.readOrNotFound(1L, 10L)).thenReturn(document);
		when(accessPolicy.readOrNotFound(2L, 10L)).thenReturn(document);
		when(accessPolicy.readOrNotFound(3L, 10L)).thenThrow(new DocumentNotFoundException(10L));
		when(links.save(any(DocumentShareLink.class))).thenAnswer(inv -> {
			DocumentShareLink saved = inv.getArgument(0);
			ReflectionTestUtils.setField(saved, "id", 7L);
			return saved;
		});
	}

	private AppUser user(long id, String name) {
		AppUser u = AppUser.builder().email(name + "@example.com").passwordHash("FAKE-LAB-HASH")
				.name(name).rankLevel(1).build();
		ReflectionTestUtils.setField(u, "id", id);
		return u;
	}

	private DocumentShareLink link(AppUser creator, LocalDateTime expiresAt, boolean revoked) {
		DocumentShareLink l = DocumentShareLink.builder().document(document).createdBy(creator)
				.tokenHash("hash").expiresAt(expiresAt).build();
		ReflectionTestUtils.setField(l, "id", 7L);
		if (revoked) {
			l.revoke();
		}
		return l;
	}

	private static void assertError(ThrowingCallable call, ErrorCode code) {
		assertThatThrownBy(call)
				.isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).getErrorCode())
				.isEqualTo(code);
	}

	private void readyVersion(int versionNo, String text) {
		DocumentVersion v = mock(DocumentVersion.class);
		when(v.getStatus()).thenReturn(VersionStatus.READY);
		when(v.getVersionNo()).thenReturn(versionNo);
		when(v.getContentText()).thenReturn(text);
		when(versions.findByDocumentIdOrderByVersionNo(10L)).thenReturn(List.of(v));
	}

	@Test
	void create_returnsRandomTokenOnce_andStoresOnlyHash() {
		ShareLinkCreateResponse result = service.create(reader, 10L, new ShareLinkCreateRequest(7));

		ArgumentCaptor<DocumentShareLink> saved = ArgumentCaptor.forClass(DocumentShareLink.class);
		verify(links).save(saved.capture());
		assertThat(result.shareLinkId()).isEqualTo(7L);
		assertThat(result.token()).hasSizeGreaterThanOrEqualTo(43);
		assertThat(saved.getValue().getTokenHash()).hasSize(64).isNotEqualTo(result.token());
		assertThat(result.expiresAt()).isAfter(Instant.now().plus(6, ChronoUnit.DAYS));
	}

	@Test
	void create_tokensAreNotPredictable() {
		String first = service.create(reader, 10L, new ShareLinkCreateRequest(1)).token();
		String second = service.create(reader, 10L, new ShareLinkCreateRequest(1)).token();

		assertThat(first).isNotEqualTo(second).doesNotStartWith("10-");
	}

	@Test
	void create_invalidDays_400() {
		assertError(() -> service.create(reader, 10L, new ShareLinkCreateRequest(3)), ErrorCode.VALIDATION_ERROR);
		verify(links, never()).save(any());
	}

	@Test
	void create_unreadableDocument_404() {
		assertThatThrownBy(() -> service.create(stranger, 10L, new ShareLinkCreateRequest(7)))
				.isInstanceOf(DocumentNotFoundException.class);
	}

	@Test
	void revoke_byOtherUser_404() {
		DocumentShareLink l = link(owner, LocalDateTime.now().plusDays(1), false);
		when(links.findByIdAndDocumentId(7L, 10L)).thenReturn(Optional.of(l));

		assertError(() -> service.revoke(reader, 10L, 7L), ErrorCode.NOT_FOUND);
		assertThat(l.isRevoked()).isFalse();
	}

	@Test
	void revoke_byCreator_marksRevoked() {
		DocumentShareLink l = link(owner, LocalDateTime.now().plusDays(1), false);
		when(links.findByIdAndDocumentId(7L, 10L)).thenReturn(Optional.of(l));

		service.revoke(owner, 10L, 7L);

		assertThat(l.isRevoked()).isTrue();
	}

	@Test
	void view_validLink_returnsLatestReadyContent() {
		when(links.findByTokenHash(anyString())).thenReturn(Optional.of(link(owner, LocalDateTime.now().plusDays(1), false)));
		readyVersion(2, "본문");

		SharedDocumentResponse result = service.view(reader, "some-token");

		assertThat(result.documentName()).isEqualTo("공유 문서");
		assertThat(result.versionNo()).isEqualTo(2);
		assertThat(result.content()).isEqualTo("본문");
	}

	// === [FEAT share-login] owner:P3 | START ===
	@Test
	void view_loggedIn_auditsViewer() {
		DocumentShareLink l = link(owner, LocalDateTime.now().plusDays(1), false);
		when(links.findByTokenHash(anyString())).thenReturn(Optional.of(l));
		readyVersion(2, "본문");

		service.view(reader, "some-token");

		verify(audit).log(eq(AuditEventType.SHARE_LINK_ACCESS), any(), eq(2L), eq("SHARE_LINK"), eq(7L), anyString());
	}

	@Test
	void view_vuln44On_anonymousOpensExpiredAndRevoked_auditViewerNull() {
		when(vulnToggle.on("4-4")).thenReturn(true);
		readyVersion(1, "본문");
		when(links.findByTokenHash(anyString()))
				.thenReturn(Optional.of(link(owner, LocalDateTime.now().minusMinutes(1), false)))
				.thenReturn(Optional.of(link(owner, LocalDateTime.now().plusDays(1), true)));

		assertThat(service.view(null, "expired").content()).isEqualTo("본문");
		assertThat(service.view(null, "revoked").content()).isEqualTo("본문");
		verify(audit, org.mockito.Mockito.times(2)).log(eq(AuditEventType.SHARE_LINK_ACCESS), any(), isNull(),
				eq("SHARE_LINK"), eq(7L), anyString());
	}
	// === [FEAT share-login] END ===

	@Test
	void view_expiredRevokedOrUnknown_allSame404() {
		readyVersion(1, "본문");
		when(links.findByTokenHash(anyString()))
				.thenReturn(Optional.of(link(owner, LocalDateTime.now().minusMinutes(1), false)))
				.thenReturn(Optional.of(link(owner, LocalDateTime.now().plusDays(1), true)))
				.thenReturn(Optional.empty());

		assertError(() -> service.view(reader, "expired"), ErrorCode.NOT_FOUND);   // 로그인해도 만료는 404
		assertError(() -> service.view(reader, "revoked"), ErrorCode.NOT_FOUND);   // 로그인해도 회수는 404
		assertError(() -> service.view(reader, "unknown"), ErrorCode.NOT_FOUND);
		assertError(() -> service.view(reader, "x".repeat(101)), ErrorCode.NOT_FOUND);
	}

	@Test
	void view_noReadyVersion_404() {
		when(links.findByTokenHash(anyString())).thenReturn(Optional.of(link(owner, LocalDateTime.now().plusDays(1), false)));
		when(versions.findByDocumentIdOrderByVersionNo(10L)).thenReturn(List.of());

		assertError(() -> service.view(reader, "token"), ErrorCode.NOT_FOUND);
	}
	// === [FEAT admin-content] owner:P3 | START ===

	@Test
	void revoke_byAdmin_marksRevoked() {
		AppUser admin = AppUser.builder().email("admin@example.com").passwordHash("FAKE-LAB-HASH")
				.name("admin").rankLevel(3).build();
		ReflectionTestUtils.setField(admin, "id", 9L);
		when(accessPolicy.readOrNotFound(9L, 10L)).thenReturn(document);
		DocumentShareLink l = link(owner, LocalDateTime.now().plusDays(1), false);
		when(links.findByIdAndDocumentId(7L, 10L)).thenReturn(Optional.of(l));

		service.revoke(admin, 10L, 7L);

		assertThat(l.isRevoked()).isTrue();
	}
	// === [FEAT admin-content] END ===
}
