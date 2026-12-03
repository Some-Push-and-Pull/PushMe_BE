// 소유: P2
package com.rookies6.DoQFlowAI.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.rookies6.DoQFlowAI.dto.response.DocumentSummaryResponse;
import com.rookies6.DoQFlowAI.dto.response.PageResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.Document;
import com.rookies6.DoQFlowAI.entity.UserRole;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.DocumentSearchRepository;
import java.util.List;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;

/** 문서 검색 단위 테스트 < API 57 > — 토글 OFF 기준 */
class DocumentSearchServiceTest {

	private DocumentSearchRepository repository;
	private DocumentSearchNativeQuery nativeQuery;
	private DocumentSearchService service;
	private AppUser me;

	@BeforeEach
	void setUp() {
		repository = mock(DocumentSearchRepository.class);
		nativeQuery = mock(DocumentSearchNativeQuery.class);
		service = new DocumentSearchService(repository, nativeQuery, mock(VulnToggle.class));
		me = AppUser.builder().email("me@example.com").passwordHash("FAKE-LAB-HASH")
				.name("me").rankLevel(2).role(UserRole.USER).build();
		ReflectionTestUtils.setField(me, "id", 1L);
		when(repository.searchAccessible(any(), anyString(), any(Pageable.class)))
				.thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));
	}

	private static void assertError(ThrowingCallable call, ErrorCode code) {
		assertThatThrownBy(call)
				.isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).getErrorCode())
				.isEqualTo(code);
	}

	@Test
	void search_queryLength_400() {
		assertError(() -> service.search(me, "  ", "createdAt,desc", 0, 20, null), ErrorCode.VALIDATION_ERROR);
		assertError(() -> service.search(me, null, "createdAt,desc", 0, 20, null), ErrorCode.VALIDATION_ERROR);
		assertError(() -> service.search(me, "a".repeat(51), "createdAt,desc", 0, 20, null), ErrorCode.VALIDATION_ERROR);
	}

	@Test
	void search_sortAndPageRange_400() {
		assertError(() -> service.search(me, "rollback", "id,desc", 0, 20, null), ErrorCode.VALIDATION_ERROR);
		assertError(() -> service.search(me, "rollback", "createdAt,desc", 0, 51, null), ErrorCode.VALIDATION_ERROR);
		assertError(() -> service.search(me, "rollback", "createdAt,desc", -1, 20, null), ErrorCode.VALIDATION_ERROR);
	}

	@Test
	void search_escapesLikeWildcards_andUsesBoundQuery() {
		service.search(me, " 50%_Off! ", "name,asc", 0, 20, null);

		ArgumentCaptor<String> pattern = ArgumentCaptor.forClass(String.class);
		ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
		verify(repository).searchAccessible(eq(1L), pattern.capture(), pageable.capture());
		assertThat(pattern.getValue()).isEqualTo("%50!%!_off!!%");
		assertThat(pageable.getValue().getSort().getOrderFor("name").getDirection()).isEqualTo(Sort.Direction.ASC);
		verify(nativeQuery, never()).searchUnsafe(any(), any(), any());
	}

	@Test
	void search_scopeAllIgnoredWhenOff() {
		service.search(me, "rollback", "createdAt,desc", 0, 20, "all");

		verify(repository).searchAccessible(eq(1L), anyString(), any(Pageable.class));
		verify(repository, never()).searchAll(anyString(), any(Pageable.class));
	}

	@Test
	void search_mapsToDocumentSummary() {
		AppUser owner = AppUser.builder().email("o@example.com").passwordHash("FAKE-LAB-HASH")
				.name("owner").rankLevel(2).role(UserRole.USER).build();
		ReflectionTestUtils.setField(owner, "id", 2L);
		Document doc = Document.builder().name("롤백 절차").description("운영").uploadedBy(owner).build();
		ReflectionTestUtils.setField(doc, "id", 10L);
		when(repository.searchAccessible(eq(1L), anyString(), any(Pageable.class)))
				.thenReturn(new PageImpl<>(List.of(doc), PageRequest.of(0, 20), 21));

		PageResponse<DocumentSummaryResponse> result = service.search(me, "롤백", "createdAt,desc", 0, 20, null);

		assertThat(result.totalElements()).isEqualTo(21);
		assertThat(result.content()).hasSize(1);
		assertThat(result.content().get(0).documentId()).isEqualTo(10L);
		assertThat(result.content().get(0).owned()).isFalse();
		assertThat(result.content().get(0).uploadedBy().name()).isEqualTo("owner");
	}
}
