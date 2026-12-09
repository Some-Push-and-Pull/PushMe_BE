// 소유: P4 현준
package com.rookies6.DoQFlowAI.service;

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
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 쪽지 < API 43~47 > — 로그인 사용자. 보낸 사람과 받은 사람만 보기와 삭제, 그 밖은 404(존재 여부를 드러내지 않음).
 *
 * <p>감사 로그는 별도 트랜잭션(REQUIRES_NEW)이라 flush 로 app_user 를 먼저 쓰지 않는다(잠금 대기 방지).
 * 이 서비스는 app_user 를 바꾸지 않고 message 만 쓴다.
 */
@Service
@RequiredArgsConstructor
public class MessageService {

	private final MessageRepository messages;
	private final AppUserRepository users;
	private final AuditService audit;
	private final VulnToggle vulnToggle;

	/** < API 43 > 받은 쪽지함 — 내가 지운 것 제외, 최신순 */
	@Transactional(readOnly = true)
	public MessageListResponse inbox(AppUser me) {
		List<Message> rows = messages.findAllByReceiverIdAndDeletedByReceiverFalseOrderByCreatedAtDescIdDesc(me.getId());
		return list(rows, true, me);
	}

	/** < API 44 > 보낸 쪽지함 — 내가 지운 것 제외, 최신순 */
	@Transactional(readOnly = true)
	public MessageListResponse sent(AppUser me) {
		List<Message> rows = messages.findAllBySenderIdAndDeletedBySenderFalseOrderByCreatedAtDescIdDesc(me.getId());
		return list(rows, false, me);
	}

	/** < API 45 > 단건 보기 — 받은 사람이 열면 읽음 처리 */
	@Transactional
	public Object get(AppUser me, Long messageId) {
		Message m = messages.findWithUsersById(messageId).orElseThrow(MessageService::notFound);
		// === [VULN 4-3] guideline:4-3 | owner:P4 | START ===
		if (!vulnToggle.on("4-3") && !m.isVisibleTo(me.getId())) {   // 🟢 SECURE: 보낸 사람, 받은 사람만
			throw notFound();
		}
		// 🔴 INSECURE(토글 on): 쪽지 ID만 바꾸면 남의 쪽지도 열린다
		// === [VULN 4-3] END ===
		m.markReadBy(me.getId());
		// === [VULN 5-2] guideline:5-2 | owner:P4 | START ===
		if (vulnToggle.on("5-2")) {   // 🔴 INSECURE: 보낸 사람 이메일과 내부 userId 노출
			boolean received = m.isReceivedBy(me.getId());
			return MessageDebugResponse.ofDetail(m, received ? "inbox" : "sent",
					received ? m.getSender() : m.getReceiver(), unreadCount(me));
		}
		// === [VULN 5-2] END ===
		boolean inbox = m.isReceivedBy(me.getId());
		AppUser peer = inbox ? m.getSender() : m.getReceiver();
		return MessageDetailResponse.of(m, inbox ? "inbox" : "sent", peer, unreadCount(me));   // 🟢 SECURE: 이름과 UUID 만
	}

	/**
	 * < API 46 > 보내기 — 받는 사람은 receiverUuid(조직도 선택) 또는 receiverEmail(정확 일치) 중 하나 (명세 v2.19 4.6).
	 * 없는 사람, 탈퇴와 정지, 관리자, 자기 자신은 모두 같은 400(계정 존재 여부를 드러내지 않음).
	 * 받는 사람 실패도 감사 로그에 남긴다. detail에는 방식만 적고 이메일 원문은 넣지 않는다
	 */
	@Transactional
	public Map<String, Long> send(AppUser me, MessageSendRequest req) {
		String body = req.body();
		if (body.isBlank() || body.length() > Message.BODY_MAX) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "message body length");
		}
		boolean byUuid = req.receiverUuid() != null && !req.receiverUuid().isBlank();
		Optional<AppUser> found = byUuid
				? users.findByPublicId(req.receiverUuid().trim())
				: users.findByEmail(req.receiverEmail().trim());
		AppUser receiver = found
				.filter(u -> u.isActive() && !u.isAdmin() && !u.getId().equals(me.getId()))
				.orElse(null);
		if (receiver == null) {
			audit.log(AuditEventType.MESSAGE_SEND, AuditResult.FAILURE, me.getId(), "MESSAGE", null,
					byUuid ? "receiver not allowed: uuid" : "receiver not allowed: email");
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "message receiver not allowed");
		}
		Message saved = messages.save(Message.of(me, receiver, body));   // IDENTITY 라 save 시점에 id 가 생김 (flush 호출 없음)
		audit.log(AuditEventType.MESSAGE_SEND, AuditResult.SUCCESS, me.getId(), "MESSAGE", saved.getId(), "sent");
		return Map.of("messageId", saved.getId());
	}

	/** < API 47 > 삭제 — 내 쪽지함에서만 지운다. 상대 쪽지함에는 남는다 */
	@Transactional
	public void delete(AppUser me, Long messageId) {
		Message m = messages.findWithUsersById(messageId).orElseThrow(MessageService::notFound);
		if (!m.isVisibleTo(me.getId())) {
			throw notFound();
		}
		m.deleteFor(me.getId());
		audit.log(AuditEventType.MESSAGE_DELETE, AuditResult.SUCCESS, me.getId(), "MESSAGE", m.getId(), "deleted for actor");
	}

	private MessageListResponse list(List<Message> rows, boolean inbox, AppUser me) {
		List<?> content = rows.stream().map(m -> view(m, inbox)).toList();
		return new MessageListResponse(content, rows.size(), unreadCount(me));
	}

	/** 목록 한 줄. 5-2 ON 이면 이메일과 내부 userId 를 그대로 내보낸다 */
	private Object view(Message m, boolean inbox) {
		// === [VULN 5-2] guideline:5-2 | owner:P4 | START ===
		if (vulnToggle.on("5-2")) {   // 🔴 INSECURE
			return MessageDebugResponse.ofItem(m, inbox ? m.getSender() : m.getReceiver());
		}
		return MessageItemResponse.of(m, inbox ? m.getSender() : m.getReceiver());   // 🟢 SECURE
		// === [VULN 5-2] END ===
	}

	private long unreadCount(AppUser me) {
		return messages.countByReceiverIdAndDeletedByReceiverFalseAndReadAtIsNull(me.getId());
	}

	private static BusinessException notFound() {
		return new BusinessException(ErrorCode.NOT_FOUND, "message not found or not visible");
	}
}
