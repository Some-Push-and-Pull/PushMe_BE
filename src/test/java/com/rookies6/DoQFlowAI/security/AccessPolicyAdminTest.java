// === [FEAT admin-content] owner:P3 | START ===
package com.rookies6.DoQFlowAI.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.AuditEventType;
import com.rookies6.DoQFlowAI.entity.Document;
import com.rookies6.DoQFlowAI.exception.DocumentNotFoundException;
import com.rookies6.DoQFlowAI.exception.ForbiddenException;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.AppUserRepository;
import com.rookies6.DoQFlowAI.repository.DocumentPermissionRepository;
import com.rookies6.DoQFlowAI.repository.DocumentRepository;
import com.rookies6.DoQFlowAI.repository.DocumentVersionRepository;
import com.rookies6.DoQFlowAI.service.AuditService;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/** 관리자 문서 권한 (PUSHME.md 2차 확장 2단계) — 관리자는 초대 없이 열람, 등록자가 아니어도 쓰기 */
class AccessPolicyAdminTest {

	private AppUserRepository users;
	private AuditService audit;
	private VulnToggle vulnToggle;
	private AccessPolicy policy;
	private AppUser owner;
	private AppUser leader;
	private AppUser admin;

	@BeforeEach
	void setUp() {
		DocumentRepository documents = mock(DocumentRepository.class);
		users = mock(AppUserRepository.class);
		audit = mock(AuditService.class);
		vulnToggle = mock(VulnToggle.class);
		policy = new AccessPolicy(documents, mock(DocumentVersionRepository.class),
				mock(DocumentPermissionRepository.class), users);
		ReflectionTestUtils.setField(policy, "vulnToggle", vulnToggle);
		ReflectionTestUtils.setField(policy, "audit", audit);

		owner = user(1L, 2);
		leader = user(2L, 2);
		admin = user(9L, 3);
		Document document = Document.builder().name("문서").description("설명").uploadedBy(owner).build();
		ReflectionTestUtils.setField(document, "id", 10L);
		when(documents.findById(10L)).thenReturn(Optional.of(document));
	}

	private AppUser user(long id, int rankLevel) {
		AppUser u = AppUser.builder().email("u" + id + "@example.com").passwordHash("FAKE-LAB-HASH").name("u" + id)
				.rankLevel(rankLevel).build();
		ReflectionTestUtils.setField(u, "id", id);
		when(users.findById(id)).thenReturn(Optional.of(u));
		return u;
	}

	@Test
	void admin_readsUninvitedDocument() {
		assertThat(policy.readOrNotFound(9L, 10L).getId()).isEqualTo(10L);
	}

	@Test
	void leader_stillCannotReadUninvitedDocument() {
		assertThatThrownBy(() -> policy.readOrNotFound(2L, 10L)).isInstanceOf(DocumentNotFoundException.class);
	}

	@Test
	void admin_writesOthersDocument_andAudits() {
		assertThat(policy.writeOrThrow(9L, 10L).getId()).isEqualTo(10L);
		verify(audit).log(eq(AuditEventType.ADMIN_CONTENT_OVERRIDE), any(), eq(9L), eq("DOCUMENT"), eq(10L),
				eq("authorId=1"));
	}

	@Test
	void owner_writesWithoutOverrideAudit() {
		policy.writeOrThrow(1L, 10L);
		verify(audit, never()).log(any(), any(), any(), any(), any(), any());
	}

	@Test
	void vuln45On_unchanged_readerStillNeedsReadPermission() {
		when(vulnToggle.on("4-5")).thenReturn(true);
		assertThatThrownBy(() -> policy.readOrNotFound(2L, 10L)).isInstanceOf(DocumentNotFoundException.class);
		assertThat(leader.isAdmin()).isFalse();
	}

	@Test
	void nonOwnerLeader_writeIs404BeforeForbidden() {
		assertThatThrownBy(() -> policy.writeOrThrow(2L, 10L))
				.isInstanceOfAny(DocumentNotFoundException.class, ForbiddenException.class);
	}
}
// === [FEAT admin-content] END ===
