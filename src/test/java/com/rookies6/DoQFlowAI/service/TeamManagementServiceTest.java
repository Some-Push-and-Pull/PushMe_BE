// === [FEAT ops] owner:P3 | START ===
package com.rookies6.DoQFlowAI.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.rookies6.DoQFlowAI.dto.request.DocumentListRequest;
import com.rookies6.DoQFlowAI.dto.response.DocumentSummaryResponse;
import com.rookies6.DoQFlowAI.dto.response.PageResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.Document;
import com.rookies6.DoQFlowAI.exception.ForbiddenException;
import com.rookies6.DoQFlowAI.repository.DocumentRepository;
import com.rookies6.DoQFlowAI.security.AccessPolicy;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

/** 운영 관리 > 문서 관리 (PUSHME.md 2차 확장 6-1) — 관리자는 전체 문서, 팀장은 본인 등록 문서만 */
class TeamManagementServiceTest {

	private AccessPolicy access;
	private DocumentRepository documents;
	private TeamManagementService service;
	private AppUser staff;
	private AppUser leader;
	private AppUser admin;
	private final DocumentListRequest request = new DocumentListRequest(null, null, null);

	@BeforeEach
	void setUp() {
		access = mock(AccessPolicy.class);
		documents = mock(DocumentRepository.class);
		service = new TeamManagementService(access, documents);
		staff = user(1L, 1);
		leader = user(2L, 2);
		admin = user(9L, 3);
		doThrow(new ForbiddenException("rankLevel=1 cannot register")).when(access).registerOrThrow(1L);
	}

	private static AppUser user(long id, int rankLevel) {
		AppUser u = AppUser.builder().email("u" + id + "@example.com").passwordHash("FAKE-LAB-HASH").name("u" + id)
				.rankLevel(rankLevel).build();
		ReflectionTestUtils.setField(u, "id", id);
		return u;
	}

	private static Document document(long id, AppUser uploader) {
		Document d = Document.builder().name("문서" + id).description("설명").uploadedBy(uploader).build();
		ReflectionTestUtils.setField(d, "id", id);
		return d;
	}

	@Test
	void admin_seesAllDocuments() {
		when(documents.findAll(any(Pageable.class)))
				.thenReturn(new PageImpl<>(List.of(document(10L, leader), document(11L, staff))));

		PageResponse<DocumentSummaryResponse> res = service.list(admin, request);

		assertThat(res.content()).hasSize(2);
		verify(documents, never()).findByUploadedById(anyLong(), any());
	}

	@Test
	void leader_seesOnlyOwnDocuments() {
		when(documents.findByUploadedById(eq(2L), any(Pageable.class)))
				.thenReturn(new PageImpl<>(List.of(document(10L, leader))));

		PageResponse<DocumentSummaryResponse> res = service.list(leader, request);

		assertThat(res.content()).hasSize(1);
		verify(documents, never()).findAll(any(Pageable.class));
	}

	@Test
	void staff_isForbidden() {
		assertThatThrownBy(() -> service.list(staff, request)).isInstanceOf(ForbiddenException.class);
		verify(documents, never()).findAll(any(Pageable.class));
		verify(documents, never()).findByUploadedById(anyLong(), any());
	}
}
// === [FEAT ops] END ===
