// 소유: P2 승혁
package com.rookies6.DoQFlowAI.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.rookies6.DoQFlowAI.entity.BoardPost;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.AppUserRepository;
import com.rookies6.DoQFlowAI.repository.BoardAttachmentRepository;
import com.rookies6.DoQFlowAI.repository.BoardCommentRepository;
import com.rookies6.DoQFlowAI.repository.BoardPostRepository;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/** A-2 게시판 목록 1-2, 1-3 네 조합 < 명세 v2.19 3.4 > — 요청은 모두 sort=title,asc */
class BoardToggleComboTest {

	private BoardPostRepository posts;
	private BoardPostNativeSearch nativeSearch;
	private VulnToggle vulnToggle;
	private BoardService service;

	@BeforeEach
	void setUp() {
		posts = mock(BoardPostRepository.class);
		nativeSearch = mock(BoardPostNativeSearch.class);
		vulnToggle = mock(VulnToggle.class);
		service = new BoardService(posts, mock(BoardCommentRepository.class), mock(BoardAttachmentRepository.class),
				mock(AppUserRepository.class), mock(AuditService.class), nativeSearch, vulnToggle);
		PageImpl<BoardPost> empty = new PageImpl<>(List.of(), PageRequest.of(0, 10), 0);
		when(posts.search(any(), any(), any(Pageable.class))).thenReturn(empty);
		when(nativeSearch.searchUnsafe(any(), any(), any(), any())).thenReturn(empty);
	}

	private void toggles(boolean v12, boolean v13) {
		when(vulnToggle.on("1-2")).thenReturn(v12);
		when(vulnToggle.on("1-3")).thenReturn(v13);
	}

	private void list() {
		service.getPosts("archive", null, "title,asc", 0, 10, "staff");
	}

	@Test
	void allOff_usesRepositoryWithWhitelistSort() {
		toggles(false, false);
		list();
		verify(posts).search(any(), any(), any(Pageable.class));
		verify(nativeSearch, never()).searchUnsafe(any(), any(), any(), any());
	}

	@Test
	void only12_keepsFixedOrder() {
		toggles(true, false);
		list();
		verify(nativeSearch).searchUnsafe(eq("archive"), any(), any(Pageable.class), eq(Sort.unsorted()));
	}

	@Test
	void only13_passesUserSortToRepository() {
		toggles(false, true);
		list();
		ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
		verify(posts).search(any(), any(), pageable.capture());
		assertThat(pageable.getValue().getSort().getOrderFor("title").getDirection()).isEqualTo(Sort.Direction.ASC);
	}

	@Test
	void both_passUserSortToNativeQuery() {
		toggles(true, true);
		list();
		ArgumentCaptor<Sort> sort = ArgumentCaptor.forClass(Sort.class);
		verify(nativeSearch).searchUnsafe(eq("archive"), any(), any(Pageable.class), sort.capture());
		assertThat(sort.getValue().getOrderFor("title").getDirection()).isEqualTo(Sort.Direction.ASC);
	}
}
