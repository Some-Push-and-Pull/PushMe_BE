// 소유: P2
package com.rookies6.DoQFlowAI.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.rookies6.DoQFlowAI.dto.request.CalendarEventCreateRequest;
import com.rookies6.DoQFlowAI.dto.response.CalendarEventResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.CalendarEvent;
import com.rookies6.DoQFlowAI.entity.CalendarVisibility;
import com.rookies6.DoQFlowAI.entity.Document;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.DocumentNotFoundException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.CalendarEventRepository;
import com.rookies6.DoQFlowAI.security.AccessPolicy;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/** 캘린더 단위 테스트 < API 78~82 > — 토글 OFF 기준 */
class CalendarEventServiceTest {

	private CalendarEventRepository events;
	private AccessPolicy accessPolicy;
	private CalendarEventService service;
	private AppUser me;
	private AppUser other;
	private Document readable;

	@BeforeEach
	void setUp() {
		events = mock(CalendarEventRepository.class);
		accessPolicy = mock(AccessPolicy.class);
		service = new CalendarEventService(events, accessPolicy, mock(AuditService.class), mock(VulnToggle.class));
		me = user(1L, "me");
		other = user(2L, "other");
		readable = Document.builder().name("배포 가이드").uploadedBy(me).build();
		ReflectionTestUtils.setField(readable, "id", 10L);
		when(accessPolicy.readOrNotFound(1L, 10L)).thenReturn(readable);
		when(accessPolicy.readOrNotFound(1L, 20L)).thenThrow(new DocumentNotFoundException(20L));
		when(accessPolicy.readOrNotFound(2L, 10L)).thenThrow(new DocumentNotFoundException(10L));
		when(events.save(any(CalendarEvent.class))).thenAnswer(inv -> {
			CalendarEvent saved = inv.getArgument(0);
			ReflectionTestUtils.setField(saved, "id", 50L);
			return saved;
		});
	}

	private static AppUser user(long id, String name) {
		AppUser u = AppUser.builder().email(name + "@example.com").passwordHash("FAKE-LAB-HASH")
				.name(name).rankLevel(1).build();
		ReflectionTestUtils.setField(u, "id", id);
		return u;
	}

	private CalendarEvent event(long id, AppUser owner, CalendarVisibility visibility, Document document) {
		CalendarEvent e = CalendarEvent.builder().owner(owner).title("일정")
				.startAt(LocalDateTime.of(2026, 12, 5, 10, 0)).endAt(LocalDateTime.of(2026, 12, 5, 11, 0))
				.visibility(visibility).document(document).build();
		ReflectionTestUtils.setField(e, "id", id);
		when(events.findById(id)).thenReturn(Optional.of(e));
		return e;
	}

	private static void assertError(ThrowingCallable call, ErrorCode code) {
		assertThatThrownBy(call)
				.isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).getErrorCode())
				.isEqualTo(code);
	}

	@Test
	void list_rangeValidation_400() {
		assertError(() -> service.list(me, "2026-12-01", "2027-02-02", null), ErrorCode.VALIDATION_ERROR);
		assertError(() -> service.list(me, "2026-12-10", "2026-12-01", null), ErrorCode.VALIDATION_ERROR);
		assertError(() -> service.list(me, "12/01", "2026-12-31", null), ErrorCode.VALIDATION_ERROR);
	}

	@Test
	void list_usesLoginUser_andIgnoresOwnerId() {
		when(events.findVisibleInRange(eq(1L), any(), any())).thenReturn(List.of());

		service.list(me, "2026-12-01", "2027-01-31", 2L);

		verify(events).findVisibleInRange(eq(1L), any(), any());
		verify(events, never()).findByOwnerInRange(anyLong(), any(), any());
	}

	@Test
	void get_otherUsersPrivateEvent_404() {
		event(7L, other, CalendarVisibility.PRIVATE, null);

		assertError(() -> service.get(me, 7L), ErrorCode.NOT_FOUND);
	}

	@Test
	void get_teamEvent_hidesDocumentViewerCannotRead() {
		event(7L, me, CalendarVisibility.TEAM, readable);

		CalendarEventResponse forOther = service.get(other, 7L);
		CalendarEventResponse forOwner = service.get(me, 7L);

		assertThat(forOther.mine()).isFalse();
		assertThat(forOther.documentId()).isNull();
		assertThat(forOwner.documentId()).isEqualTo(10L);
		assertThat(forOwner.documentName()).isEqualTo("배포 가이드");
		assertThat(forOwner.ownerName()).isEqualTo("me");
	}

	@Test
	void create_defaultsToPrivate_andParsesOffsetTime() {
		CalendarEventResponse result = service.create(me,
				new CalendarEventCreateRequest(" 주간 회의 ", "2026-12-05T01:00:00.000Z", "2026-12-05T02:00:00Z", null, 10L));

		assertThat(result.eventId()).isEqualTo(50L);
		assertThat(result.title()).isEqualTo("주간 회의");
		assertThat(result.visibility()).isEqualTo("PRIVATE");
		assertThat(result.mine()).isTrue();
		assertThat(result.documentId()).isEqualTo(10L);
	}

	@Test
	void create_invalidInput_400() {
		assertError(() -> service.create(me, new CalendarEventCreateRequest(" ", "2026-12-05T10:00", "2026-12-05T11:00", "TEAM", null)),
				ErrorCode.VALIDATION_ERROR);
		assertError(() -> service.create(me, new CalendarEventCreateRequest("x".repeat(101), "2026-12-05T10:00", "2026-12-05T11:00", "TEAM", null)),
				ErrorCode.VALIDATION_ERROR);
		assertError(() -> service.create(me, new CalendarEventCreateRequest("t", "2026-12-05T11:00", "2026-12-05T10:00", "TEAM", null)),
				ErrorCode.VALIDATION_ERROR);
		assertError(() -> service.create(me, new CalendarEventCreateRequest("t", "2026-12-05T10:00", "2026-12-05T11:00", "PUBLIC", null)),
				ErrorCode.VALIDATION_ERROR);
		assertError(() -> service.create(me, new CalendarEventCreateRequest("t", "2026-12-05T10:00", "2026-12-05T11:00", "TEAM", 20L)),
				ErrorCode.VALIDATION_ERROR);
		verify(events, never()).save(any());
	}

	@Test
	void update_byOtherUser_404_evenForTeamEvent() {
		event(7L, me, CalendarVisibility.TEAM, null);
		Map<String, Object> patch = new HashMap<>();
		patch.put("title", "바꿈");

		assertError(() -> service.update(other, 7L, patch), ErrorCode.NOT_FOUND);
		assertError(() -> service.delete(other, 7L), ErrorCode.NOT_FOUND);
		verify(events, never()).delete(any());
	}

	@Test
	void update_onlyGivenFields_andNullDocumentUnlinks() {
		CalendarEvent e = event(7L, me, CalendarVisibility.PRIVATE, readable);
		Map<String, Object> patch = new HashMap<>();
		patch.put("title", "새 제목");
		patch.put("documentId", null);

		CalendarEventResponse result = service.update(me, 7L, patch);

		assertThat(result.title()).isEqualTo("새 제목");
		assertThat(result.visibility()).isEqualTo("PRIVATE");
		assertThat(e.getDocument()).isNull();
	}

	@Test
	void update_emptyPatch_400() {
		event(7L, me, CalendarVisibility.PRIVATE, null);

		assertError(() -> service.update(me, 7L, Map.of("unknown", "x")), ErrorCode.VALIDATION_ERROR);
	}
	// === [FEAT admin-content] owner:P3 | START ===

	private static AppUser admin() {
		AppUser u = AppUser.builder().email("admin@example.com").passwordHash("FAKE-LAB-HASH")
				.name("admin").rankLevel(3).build();
		ReflectionTestUtils.setField(u, "id", 9L);
		return u;
	}

	@Test
	void admin_seesAndEditsOthersPrivateEvent() {
		AppUser admin = admin();
		CalendarEvent e = event(7L, other, CalendarVisibility.PRIVATE, null);
		Map<String, Object> patch = new HashMap<>();
		patch.put("title", "관리자 수정");

		assertThat(service.get(admin, 7L)).isNotNull();
		service.update(admin, 7L, patch);
		service.delete(admin, 7L);

		assertThat(e.getTitle()).isEqualTo("관리자 수정");
		verify(events).delete(e);
	}

	@Test
	void admin_listIncludesAllEvents() {
		when(events.findAllInRange(any(), any())).thenReturn(List.of());

		service.list(admin(), "2026-12-01", "2027-01-31", null);

		verify(events).findAllInRange(any(), any());
		verify(events, never()).findVisibleInRange(anyLong(), any(), any());
	}
	// === [FEAT admin-content] END ===
}
