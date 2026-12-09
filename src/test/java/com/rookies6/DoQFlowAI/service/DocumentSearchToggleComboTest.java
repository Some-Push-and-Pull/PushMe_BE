// 소유: P2 승혁
package com.rookies6.DoQFlowAI.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.DocumentSearchRepository;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;

/** A-1 문서 검색 1-2, 1-3 네 조합 < 명세 v2.19 3.3 > — 요청은 모두 q=a&sort=name,asc&scope=all */
class DocumentSearchToggleComboTest {

	private DocumentSearchRepository repository;
	private DocumentSearchNativeQuery nativeQuery;
	private VulnToggle vulnToggle;
	private DocumentSearchService service;
	private AppUser me;

	@BeforeEach
	void setUp() {
		repository = mock(DocumentSearchRepository.class);
		nativeQuery = mock(DocumentSearchNativeQuery.class);
		vulnToggle = mock(VulnToggle.class);
		service = new DocumentSearchService(repository, nativeQuery, vulnToggle);
		me = AppUser.builder().email("me@example.com").passwordHash("FAKE-LAB-HASH")
				.name("me").rankLevel(1).build();
		ReflectionTestUtils.setField(me, "id", 1L);
		PageImpl<com.rookies6.DoQFlowAI.entity.Document> empty = new PageImpl<>(List.of(), PageRequest.of(0, 20), 0);
		when(repository.searchAccessible(any(), anyString(), any(Pageable.class))).thenReturn(empty);
		when(repository.searchAll(anyString(), any(Pageable.class))).thenReturn(empty);
		when(nativeQuery.searchUnsafe(any(), any(), any(), anyBoolean(), any())).thenReturn(empty);
	}

	private void toggles(boolean v12, boolean v13) {
		when(vulnToggle.on("1-2")).thenReturn(v12);
		when(vulnToggle.on("1-3")).thenReturn(v13);
	}

	private void search() {
		service.search(me, "a", "name,asc", 0, 20, "all");
	}

	@Test
	void allOff_keepsAccessCondition() {
		toggles(false, false);
		search();
		verify(repository).searchAccessible(eq(1L), anyString(), any(Pageable.class));
		verify(repository, never()).searchAll(anyString(), any(Pageable.class));
		verify(nativeQuery, never()).searchUnsafe(any(), any(), any(), anyBoolean(), any());
	}

	@Test
	void only12_keepsAccessConditionAndFixedOrder() {
		toggles(true, false);
		search();
		verify(nativeQuery).searchUnsafe(eq(1L), eq("a"), any(Pageable.class), eq(false), eq(Sort.unsorted()));
	}

	@Test
	void only13_searchesAllWithUserSort() {
		toggles(false, true);
		search();
		ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
		verify(repository).searchAll(anyString(), pageable.capture());
		assertThat(pageable.getValue().getSort().getOrderFor("name").getDirection()).isEqualTo(Sort.Direction.ASC);
	}

	@Test
	void both_passScopeAllAndUserSortToNativeQuery() {
		toggles(true, true);
		search();
		ArgumentCaptor<Sort> sort = ArgumentCaptor.forClass(Sort.class);
		verify(nativeQuery).searchUnsafe(eq(1L), eq("a"), any(Pageable.class), eq(true), sort.capture());
		assertThat(sort.getValue().getOrderFor("name").getDirection()).isEqualTo(Sort.Direction.ASC);
		verify(repository, never()).searchAll(anyString(), any(Pageable.class));
	}
}
