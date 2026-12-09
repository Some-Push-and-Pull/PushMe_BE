// 소유: P4 현준
package com.rookies6.DoQFlowAI.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.rookies6.DoQFlowAI.dto.request.MessageSendRequest;
import com.rookies6.DoQFlowAI.dto.response.MessageDebugResponse;
import com.rookies6.DoQFlowAI.dto.response.MessageDetailResponse;
import com.rookies6.DoQFlowAI.dto.response.MessageItemResponse;
import com.rookies6.DoQFlowAI.dto.response.MessageListResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.AuditEventType;
import com.rookies6.DoQFlowAI.entity.AuditResult;
import com.rookies6.DoQFlowAI.entity.Message;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.AppUserRepository;
import com.rookies6.DoQFlowAI.repository.MessageRepository;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/** 쪽지 단위 테스트 < API 43~47 > — 기본은 토글 OFF, 일부는 4-3, 5-2 ON */
class MessageServiceTest {

	private MessageRepository messages;
	private AppUserRepository users;
	private AuditService audit;
	private VulnToggle vulnToggle;
	private MessageService service;
	private AppUser alice;
	private AppUser bob;
	private AppUser carol;
	private AppUser admin;

	@BeforeEach
	void setUp() {
		messages = mock(MessageRepository.class);
		users = mock(AppUserRepository.class);
		audit = mock(AuditService.class);
		vulnToggle = mock(VulnToggle.class);
		service = new MessageService(messages, users, audit, vulnToggle);
		alice = user(1L, "alice@example.com", 1);
		bob = user(2L, "bob@example.com", 1);
		carol = user(3L, "carol@example.com", 1);
		admin = user(9L, "admin@pushme.md", 3);
	}

	private AppUser user(long id, String email, int rankLevel) {
		AppUser u = AppUser.builder().email(email).passwordHash("x").name(email.substring(0, 3)).rankLevel(rankLevel).build();
		ReflectionTestUtils.setField(u, "id", id);
		when(users.findByEmail(email)).thenReturn(Optional.of(u));
		return u;
	}

	private Message message(long id, AppUser from, AppUser to, String body) {
		Message m = Message.of(from, to, body);
		ReflectionTestUtils.setField(m, "id", id);
		when(messages.findWithUsersById(id)).thenReturn(Optional.of(m));
		return m;
	}

	@Test
	void sendSavesAndAudits() {
		when(messages.save(any(Message.class))).thenAnswer(inv -> {
			Message m = inv.getArgument(0);
			ReflectionTestUtils.setField(m, "id", 10L);
			return m;
		});
		Map<String, Long> result = service.send(alice, new MessageSendRequest("bob@example.com", null, "안녕"));
		assertThat(result).containsEntry("messageId", 10L);
		verify(audit).log(eq(AuditEventType.MESSAGE_SEND), any(), eq(1L), eq("MESSAGE"), eq(10L), any());
	}

	@Test
	void sendRejectsUnknownAdminSelfAndInactiveWithSameError() {
		when(users.findByEmail("nobody@example.com")).thenReturn(Optional.empty());
		ReflectionTestUtils.setField(carol, "status", com.rookies6.DoQFlowAI.entity.UserStatus.WITHDRAWN);
		for (String to : List.of("nobody@example.com", "admin@pushme.md", "alice@example.com", "carol@example.com")) {
			assertThatThrownBy(() -> service.send(alice, new MessageSendRequest(to, null, "hi")))
					.isInstanceOf(BusinessException.class)
					.extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR);
		}
		verify(messages, never()).save(any());
	}

	@Test
	void sendByUuid_findsReceiverByPublicId() {
		when(users.findByPublicId(bob.getPublicId())).thenReturn(Optional.of(bob));
		when(messages.save(any(Message.class))).thenAnswer(inv -> {
			Message m = inv.getArgument(0);
			ReflectionTestUtils.setField(m, "id", 11L);
			return m;
		});

		assertThat(service.send(alice, new MessageSendRequest(null, bob.getPublicId(), "안녕"))).containsEntry("messageId", 11L);
		verify(users, never()).findByEmail("bob@example.com");
	}

	@Test
	void sendByUuid_rejectsUnknownAdminSelfWithSameError() {
		when(users.findByPublicId("nope")).thenReturn(Optional.empty());
		when(users.findByPublicId(admin.getPublicId())).thenReturn(Optional.of(admin));
		when(users.findByPublicId(alice.getPublicId())).thenReturn(Optional.of(alice));
		for (String to : List.of("nope", admin.getPublicId(), alice.getPublicId())) {
			assertThatThrownBy(() -> service.send(alice, new MessageSendRequest(null, to, "hi")))
					.isInstanceOf(BusinessException.class)
					.extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR);
		}
		verify(messages, never()).save(any());
	}

	@Test
	void sendFailure_auditsMethodOnly_withoutEmail() {
		when(users.findByEmail("nobody@example.com")).thenReturn(Optional.empty());
		when(users.findByPublicId("nope")).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.send(alice, new MessageSendRequest("nobody@example.com", null, "hi")))
				.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> service.send(alice, new MessageSendRequest(null, "nope", "hi")))
				.isInstanceOf(BusinessException.class);

		verify(audit).log(AuditEventType.MESSAGE_SEND, AuditResult.FAILURE, 1L, "MESSAGE", null, "receiver not allowed: email");
		verify(audit).log(AuditEventType.MESSAGE_SEND, AuditResult.FAILURE, 1L, "MESSAGE", null, "receiver not allowed: uuid");
	}

	@Test
	void receiverOpeningMarksReadAndShowsSender() {
		Message m = message(5L, alice, bob, "본문");
		when(messages.countByReceiverIdAndDeletedByReceiverFalseAndReadAtIsNull(2L)).thenReturn(0L);
		Object result = service.get(bob, 5L);
		assertThat(m.getReadAt()).isNotNull();
		assertThat(result).isInstanceOf(MessageDetailResponse.class);
		MessageDetailResponse d = (MessageDetailResponse) result;
		assertThat(d.box()).isEqualTo("inbox");
		assertThat(d.peerName()).isEqualTo(alice.getName());
		assertThat(d.peerId()).isEqualTo(alice.getPublicId());
	}

	@Test
	void senderOpeningDoesNotMarkRead() {
		Message m = message(5L, alice, bob, "본문");
		service.get(alice, 5L);
		assertThat(m.getReadAt()).isNull();
	}

	@Test
	void othersGetNotFound() {
		message(5L, alice, bob, "본문");
		assertThatThrownBy(() -> service.get(carol, 5L)).isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
		assertThatThrownBy(() -> service.delete(carol, 5L)).isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
		when(messages.findWithUsersById(99L)).thenReturn(Optional.empty());
		assertThatThrownBy(() -> service.get(alice, 99L)).isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
	}

	@Test
	void deleteHidesOnlyForActor() {
		Message m = message(5L, alice, bob, "본문");
		service.delete(alice, 5L);
		assertThat(m.isVisibleTo(1L)).isFalse();
		assertThat(m.isVisibleTo(2L)).isTrue();
		assertThatThrownBy(() -> service.get(alice, 5L)).isInstanceOf(BusinessException.class);
		verify(audit).log(eq(AuditEventType.MESSAGE_DELETE), any(), eq(1L), eq("MESSAGE"), eq(5L), any());
	}

	@Test
	void inboxListsSafeItemsWithUnreadCount() {
		Message m = message(5L, alice, bob, "가".repeat(80));
		when(messages.findAllByReceiverIdAndDeletedByReceiverFalseOrderByCreatedAtDescIdDesc(2L)).thenReturn(List.of(m));
		when(messages.countByReceiverIdAndDeletedByReceiverFalseAndReadAtIsNull(2L)).thenReturn(1L);
		MessageListResponse list = service.inbox(bob);
		assertThat(list.totalElements()).isEqualTo(1);
		assertThat(list.unreadCount()).isEqualTo(1);
		MessageItemResponse item = (MessageItemResponse) list.content().get(0);
		assertThat(item.preview()).hasSize(60);
		assertThat(item.read()).isFalse();
	}

	@Test
	void vuln43OnLetsOthersRead() {
		when(vulnToggle.on("4-3")).thenReturn(true);
		message(5L, alice, bob, "비밀");
		assertThat(service.get(carol, 5L)).isNotNull();
	}

	@Test
	void vuln52OnExposesEmailAndInternalId() {
		when(vulnToggle.on("5-2")).thenReturn(true);
		message(5L, alice, bob, "본문");
		Object result = service.get(bob, 5L);
		assertThat(result).isInstanceOf(MessageDebugResponse.class);
		assertThat(((MessageDebugResponse) result).senderEmail()).isEqualTo("alice@example.com");
		assertThat(((MessageDebugResponse) result).senderUserId()).isEqualTo(1L);
		MessageDebugResponse debug = (MessageDebugResponse) result;
		assertThat(debug.box()).isEqualTo("inbox");
		assertThat(debug.peerName()).isEqualTo("ali");
		assertThat(debug.peerRankLevel()).isEqualTo(1);
		assertThat(debug.unreadCount()).isEqualTo(0L);
	}
	// === [FEAT admin-content] owner:P3 | START ===

	@Test
	void admin_stillCannotReadOthersMessage() {
		message(5L, alice, bob, "본문");
		assertThatThrownBy(() -> service.get(admin, 5L)).isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
	}
	// === [FEAT admin-content] END ===
}
