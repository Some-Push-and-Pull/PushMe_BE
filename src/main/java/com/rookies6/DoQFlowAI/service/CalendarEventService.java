// 소유: P2
package com.rookies6.DoQFlowAI.service;

import com.rookies6.DoQFlowAI.dto.request.CalendarEventCreateRequest;
import com.rookies6.DoQFlowAI.dto.response.ApiTime;
import com.rookies6.DoQFlowAI.dto.response.CalendarEventResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.AuditEventType;
import com.rookies6.DoQFlowAI.entity.AuditResult;
import com.rookies6.DoQFlowAI.entity.CalendarEvent;
import com.rookies6.DoQFlowAI.entity.CalendarVisibility;
import com.rookies6.DoQFlowAI.entity.Document;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.DocumentNotFoundException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.CalendarEventRepository;
import com.rookies6.DoQFlowAI.security.AccessPolicy;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 캘린더 < API 78~82 >. 조회는 내 일정 + 팀 공개 일정, 수정과 삭제는 등록자만(아니면 404) */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CalendarEventService {

	private static final int MAX_TITLE_LENGTH = 100;
	private static final long MAX_RANGE_DAYS = 61;
	private static final Set<String> PATCH_KEYS = Set.of("title", "startAt", "endAt", "visibility", "documentId");

	private final CalendarEventRepository events;
	private final AccessPolicy accessPolicy;
	private final AuditService auditService;
	private final VulnToggle vulnToggle;

	public List<CalendarEventResponse> list(AppUser me, String fromRaw, String toRaw, Long ownerId) {
		LocalDate from = parseDate(fromRaw);
		LocalDate to = parseDate(toRaw);
		if (to.isBefore(from)) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "조회 기간 역전: from=" + from + ", to=" + to);
		}
		checkRangeLimit(from, to);
		LocalDateTime start = from.atStartOfDay();
		LocalDateTime end = to.atTime(LocalTime.MAX);
		return findForList(me, start, end, ownerId).stream()
				.map(e -> toResponse(e, me))
				.toList();
	}

	public CalendarEventResponse get(AppUser me, Long eventId) {
		CalendarEvent event = events.findById(eventId)
				.filter(e -> e.isVisibleTo(me.getId()) || me.isAdmin())   // 관리자는 비공개 일정도 열람
				.orElseThrow(() -> notFound(eventId));
		return toResponse(event, me);
	}

	@Transactional
	public CalendarEventResponse create(AppUser me, CalendarEventCreateRequest request) {
		String title = validTitle(request.title());
		LocalDateTime startAt = parseTime(request.startAt());
		LocalDateTime endAt = parseTime(request.endAt());
		checkPeriod(startAt, endAt);
		CalendarVisibility visibility = request.visibility() == null
				? CalendarVisibility.PRIVATE
				: parseVisibility(request.visibility());
		Document document = linkableDocument(me, request.documentId());

		CalendarEvent saved = events.save(CalendarEvent.builder()
				.owner(me)
				.title(title)
				.startAt(startAt)
				.endAt(endAt)
				.visibility(visibility)
				.document(document)
				.build());
		return toResponse(saved, me);
	}

	@Transactional
	public CalendarEventResponse update(AppUser me, Long eventId, Map<String, Object> patch) {
		CalendarEvent event = editableEvent(me, eventId);
		if (patch == null || patch.keySet().stream().noneMatch(PATCH_KEYS::contains)) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "수정할 항목 없음: eventId=" + eventId);
		}

		String title = patch.containsKey("title") ? validTitle(asString(patch.get("title"))) : event.getTitle();
		LocalDateTime startAt = patch.containsKey("startAt") ? parseTime(asString(patch.get("startAt"))) : event.getStartAt();
		LocalDateTime endAt = patch.containsKey("endAt") ? parseTime(asString(patch.get("endAt"))) : event.getEndAt();
		checkPeriod(startAt, endAt);
		CalendarVisibility visibility = patch.containsKey("visibility")
				? parseVisibility(asString(patch.get("visibility")))
				: event.getVisibility();
		Document document = patch.containsKey("documentId")
				? linkableDocument(me, asLong(patch.get("documentId")))
				: event.getDocument();

		event.update(title, startAt, endAt, visibility, document);
		return toResponse(event, me);
	}

	@Transactional
	public void delete(AppUser me, Long eventId) {
		CalendarEvent event = editableEvent(me, eventId);
		events.delete(event);

		auditService.log(
				AuditEventType.CALENDAR_EVENT_DELETE,
				AuditResult.SUCCESS,
				me.getId(),
				"CALENDAR_EVENT",
				eventId,
				"ownerId=" + (event.getOwner() != null ? event.getOwner().getId() : null)
		);
	}

	private List<CalendarEvent> findForList(AppUser me, LocalDateTime from, LocalDateTime to, Long ownerId) {
		// === [FEAT admin-content] owner:P3 | START ===
		if (me.isAdmin()) {   // 관리자는 비공개 포함 전체 일정
			return events.findAllInRange(from, to);
		}
		// === [FEAT admin-content] END ===
		// === [VULN 1-3] guideline:1-3 | owner:P2 | START ===
		if (vulnToggle.on("1-3") && ownerId != null) {   // 🔴 INSECURE
			// 요청의 ownerId를 그대로 믿어 그 사람의 비공개 일정까지 조회
			return events.findByOwnerInRange(ownerId, from, to);
		} else {                                         // 🟢 SECURE
			// ownerId는 무시하고 로그인 사용자 기준
			return events.findVisibleInRange(me.getId(), from, to);
		}
		// === [VULN 1-3] END ===
	}

	private void checkRangeLimit(LocalDate from, LocalDate to) {
		// === [VULN 1-3] guideline:1-3 | owner:P2 | START ===
		if (vulnToggle.on("1-3")) {   // 🔴 INSECURE
			// 조회 기간 상한 생략
			return;
		} else {                       // 🟢 SECURE
			if (ChronoUnit.DAYS.between(from, to) > MAX_RANGE_DAYS) {
				throw new BusinessException(ErrorCode.VALIDATION_ERROR, "조회 기간 62일 초과: from=" + from + ", to=" + to);
			}
		}
		// === [VULN 1-3] END ===
	}

	private CalendarEvent editableEvent(AppUser me, Long eventId) {
		CalendarEvent event = events.findById(eventId).orElseThrow(() -> notFound(eventId));
		// === [VULN 4-3] guideline:4-3 | owner:P2 | START ===
		if (vulnToggle.on("4-3")) {   // 🔴 INSECURE
			// 등록자 확인 생략, 일정 ID만 알면 남의 일정(비공개 포함)도 수정, 삭제
			return event;
		} else {                       // 🟢 SECURE: 등록자 또는 관리자
			if (!event.isOwnedBy(me.getId()) && !adminOverride(me, event)) {
				throw notFound(eventId);
			}
			return event;
		}
		// === [VULN 4-3] END ===
	}

	// === [FEAT admin-content] owner:P3 | START ===
	/** 등록자가 아닌 관리자(직급 3)의 일정 수정, 삭제. 허용하면 감사 로그에 원래 등록자를 남긴다 */
	private boolean adminOverride(AppUser me, CalendarEvent event) {
		if (!me.isAdmin()) {
			return false;
		}
		auditService.log(AuditEventType.ADMIN_CONTENT_OVERRIDE, AuditResult.SUCCESS, me.getId(), "CALENDAR_EVENT",
				event.getId(), "authorId=" + (event.getOwner() != null ? event.getOwner().getId() : null));
		return true;
	}
	// === [FEAT admin-content] END ===

	private Document linkableDocument(AppUser me, Long documentId) {
		if (documentId == null) {
			return null;
		}
		try {
			return accessPolicy.readOrNotFound(me.getId(), documentId);
		} catch (DocumentNotFoundException e) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "연결할 수 없는 문서: documentId=" + documentId);
		}
	}

	private CalendarEventResponse toResponse(CalendarEvent event, AppUser me) {
		Document document = event.getDocument();
		boolean showDocument = document != null && canRead(me, document.getId());
		return new CalendarEventResponse(
				event.getId(),
				event.getTitle(),
				ApiTime.toInstant(event.getStartAt()),
				ApiTime.toInstant(event.getEndAt()),
				event.getVisibility().name(),
				event.getOwner() != null ? event.getOwner().getName() : null,
				event.isOwnedBy(me.getId()),
				showDocument ? document.getId() : null,
				showDocument ? document.getName() : null
		);
	}

	private boolean canRead(AppUser me, Long documentId) {
		try {
			accessPolicy.readOrNotFound(me.getId(), documentId);
			return true;
		} catch (DocumentNotFoundException e) {
			return false;
		}
	}

	private static String validTitle(String raw) {
		String title = raw == null ? "" : raw.trim();
		if (title.isEmpty() || title.length() > MAX_TITLE_LENGTH) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "제목 길이 오류: length=" + title.length());
		}
		return title;
	}

	private static void checkPeriod(LocalDateTime startAt, LocalDateTime endAt) {
		if (endAt.isBefore(startAt)) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "끝 시각이 시작보다 빠름");
		}
	}

	private static CalendarVisibility parseVisibility(String raw) {
		try {
			return CalendarVisibility.valueOf(raw);
		} catch (IllegalArgumentException | NullPointerException e) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "공개 범위 오류: visibility=" + raw);
		}
	}

	private static LocalDate parseDate(String raw) {
		try {
			return LocalDate.parse(raw == null ? "" : raw);
		} catch (DateTimeParseException e) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "날짜 형식 오류(yyyy-MM-dd): " + raw);
		}
	}

	/** ISO 8601. 오프셋이 있으면 서버 시간대로 바꾸고, 없으면 서버 로컬 시각으로 본다. DATETIME이라 초 단위로 자른다 */
	private static LocalDateTime parseTime(String raw) {
		if (raw == null || raw.isBlank()) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "시작과 끝 시각 누락");
		}
		try {
			return LocalDateTime.ofInstant(OffsetDateTime.parse(raw).toInstant(), ZoneId.systemDefault())
					.truncatedTo(ChronoUnit.SECONDS);
		} catch (DateTimeParseException e) {
			try {
				return LocalDateTime.parse(raw).truncatedTo(ChronoUnit.SECONDS);
			} catch (DateTimeParseException e2) {
				throw new BusinessException(ErrorCode.VALIDATION_ERROR, "시각 형식 오류: " + raw);
			}
		}
	}

	private static String asString(Object value) {
		if (value == null || value instanceof String) {
			return (String) value;
		}
		throw new BusinessException(ErrorCode.VALIDATION_ERROR, "문자열 필드 형식 오류");
	}

	private static Long asLong(Object value) {
		if (value == null) {
			return null;
		}
		if (value instanceof Number number) {
			return number.longValue();
		}
		throw new BusinessException(ErrorCode.VALIDATION_ERROR, "documentId 형식 오류");
	}

	private static BusinessException notFound(Long eventId) {
		return new BusinessException(ErrorCode.NOT_FOUND, "일정 없음 또는 권한 없음: eventId=" + eventId);
	}
}
