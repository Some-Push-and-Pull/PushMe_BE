// 소유: P4 현준
package com.rookies6.DoQFlowAI.service;

import com.rookies6.DoQFlowAI.dto.request.PollCreateRequest;
import com.rookies6.DoQFlowAI.dto.request.PollUpdateRequest;
import com.rookies6.DoQFlowAI.dto.request.PollVoteRequest;
import com.rookies6.DoQFlowAI.dto.response.ApiTime;
import com.rookies6.DoQFlowAI.dto.response.PollDetailResponse;
import com.rookies6.DoQFlowAI.dto.response.PollListResponse;
import com.rookies6.DoQFlowAI.dto.response.PollSummaryResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.AuditEventType;
import com.rookies6.DoQFlowAI.entity.AuditResult;
import com.rookies6.DoQFlowAI.entity.Poll;
import com.rookies6.DoQFlowAI.entity.PollOption;
import com.rookies6.DoQFlowAI.entity.PollVote;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.PollOptionRepository;
import com.rookies6.DoQFlowAI.repository.PollRepository;
import com.rookies6.DoQFlowAI.repository.PollVoteRepository;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 투표 및 설문 < API 48~52 > — 만들기와 투표는 로그인 사용자, 마감은 작성자만.
 *
 * <p>마감은 서버 시각으로만 판정하고, 한 사람 한 표는 서비스와 DB(uk_poll_vote_poll_user) 둘 다에서 막는다.
 * 득표수는 저장하지 않고 매번 센다. 이 서비스는 app_user 를 바꾸지 않으며 flush 를 부르지 않는다.
 */
@Service
@RequiredArgsConstructor
public class PollService {

	public enum Tab { OPEN, CLOSED, MINE }

	private final PollRepository polls;
	private final PollOptionRepository options;
	private final PollVoteRepository votes;
	private final AuditService audit;
	private final VulnToggle vulnToggle;

	/** < API 48 > 목록 — open(진행 중), closed(마감), mine(내가 만든 투표). 서버 시각 기준 */
	@Transactional(readOnly = true)
	public PollListResponse list(AppUser me, Tab tab) {
		LocalDateTime now = LocalDateTime.now();
		List<Poll> rows = switch (tab) {
			case OPEN -> polls.findAllByClosedEarlyFalseAndClosesAtAfterOrderByCreatedAtDescIdDesc(now);
			case CLOSED -> polls.findClosed(now);
			case MINE -> polls.findAllByAuthorIdOrderByCreatedAtDescIdDesc(me.getId());
		};
		List<Long> ids = rows.stream().map(Poll::getId).toList();
		Map<Long, Long> voters = new HashMap<>();
		Set<Long> voted = new HashSet<>();
		if (!ids.isEmpty()) {
			votes.countVotersByPoll(ids).forEach(r -> voters.put((Long) r[0], (Long) r[1]));
			voted.addAll(votes.findVotedPollIds(me.getId(), ids));
		}
		List<PollSummaryResponse> content = rows.stream()
				.map(p -> PollSummaryResponse.of(p, voters.getOrDefault(p.getId(), 0L), voted.contains(p.getId()), me.getId(), now))
				.toList();
		return new PollListResponse(content, ApiTime.toInstant(now));
	}

	/** < API 49 > 상세와 결과 */
	@Transactional(readOnly = true)
	public PollDetailResponse get(AppUser me, Long pollId) {
		return detail(me, pollOrThrow(pollId));
	}

	/** < API 50 > 만들기 — 제목 1~100자, 선택지 2~10개(각 1~50자, 중복 불가), 마감은 서버 시각보다 뒤 */
	@Transactional
	public Map<String, Long> create(AppUser me, PollCreateRequest req) {
		String title = req.title().trim();
		List<String> labels = req.options().stream().map(String::trim).toList();
		LocalDateTime closesAt = LocalDateTime.ofInstant(req.closesAt(), ZoneId.systemDefault());
		if (title.isEmpty() || title.length() > Poll.TITLE_MAX
				|| labels.size() < PollOption.MIN_COUNT || labels.size() > PollOption.MAX_COUNT
				|| labels.stream().anyMatch(l -> l.isEmpty() || l.length() > PollOption.LABEL_MAX)
				|| Set.copyOf(labels).size() != labels.size()
				|| !closesAt.isAfter(LocalDateTime.now())) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "invalid poll create request");
		}
		Poll poll = polls.save(Poll.of(me, title, closesAt));   // IDENTITY 라 save 시점에 id 가 생김
		for (int i = 0; i < labels.size(); i++) {
			options.save(PollOption.of(poll, labels.get(i), i));
		}
		audit.log(AuditEventType.POLL_CREATE, AuditResult.SUCCESS, me.getId(), "POLL", poll.getId(), "options " + labels.size());
		return Map.of("pollId", poll.getId());
	}

	/** < API 51 > 투표하기 — 그 투표의 선택지만, 한 사람 한 표, 마감 후 거부 */
	@Transactional
	public PollDetailResponse vote(AppUser me, Long pollId, PollVoteRequest req) {
		Poll poll = pollOrThrow(pollId);
		// === [VULN 8-1] guideline:8-1 | owner:P4 | START ===
		boolean logicBypass = vulnToggle.on("8-1");
		if (!logicBypass && poll.isClosed(LocalDateTime.now())) {   // 🟢 SECURE: 마감은 서버 시각으로 판정
			throw new BusinessException(ErrorCode.POLL_CLOSED, "poll closed: " + pollId);
		}
		// 🔴 INSECURE(토글 on): 마감 확인을 건너뛰고, 아래에서 요청의 weight 로 투표수를 직접 늘린다
		// === [VULN 8-1] END ===
		PollOption option = options.findWithPollById(req.optionId())
				.orElseThrow(() -> new BusinessException(ErrorCode.VALIDATION_ERROR, "option not found"));
		// === [VULN 1-3] guideline:1-3 | owner:P4 | START ===
		if (!vulnToggle.on("1-3") && !option.belongsTo(pollId)) {   // 🟢 SECURE: 그 투표의 선택지만
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "option of another poll");
		}
		// 🔴 INSECURE(토글 on): 다른 투표의 선택지 ID 도 통과해 그 투표의 득표수가 늘어난다
		// === [VULN 1-3] END ===
		if (votes.existsByPollIdAndUserId(pollId, me.getId())) {
			throw new BusinessException(ErrorCode.ALREADY_VOTED, "already voted: " + pollId);
		}
		// === [VULN 8-1] guideline:8-1 | owner:P4 | START ===
		PollVote vote = (logicBypass && req.weight() != null && req.weight() >= 1)
				? PollVote.weighted(poll, option, me, req.weight())   // 🔴 INSECURE: 요청 가중치 그대로
				: PollVote.of(poll, option, me);                       // 🟢 SECURE: 항상 1표
		// === [VULN 8-1] END ===
		try {
			votes.save(vote);
		} catch (DataIntegrityViolationException e) {   // 동시에 두 번 누른 경우 DB UNIQUE 가 막는다
			throw new BusinessException(ErrorCode.ALREADY_VOTED, "duplicate vote blocked by unique key", e);
		}
		audit.log(AuditEventType.POLL_VOTE, AuditResult.SUCCESS, me.getId(), "POLL", pollId, "option " + option.getId());
		return detail(me, poll);
	}

	/** < API 52 > 지금 마감 — 작성자만, 이미 마감이면 409 */
	@Transactional
	public PollDetailResponse close(AppUser me, Long pollId) {
		Poll poll = pollOrThrow(pollId);
		if (!poll.isAuthoredBy(me.getId()) && !adminOverride(me, poll)) {   // 작성자 또는 관리자
			throw new BusinessException(ErrorCode.FORBIDDEN, "not poll author");
		}
		if (poll.isClosed(LocalDateTime.now())) {
			throw new BusinessException(ErrorCode.POLL_CLOSED, "already closed: " + pollId);
		}
		poll.closeNow();
		audit.log(AuditEventType.POLL_CLOSE, AuditResult.SUCCESS, me.getId(), "POLL", pollId, "closed early");
		return detail(me, poll);
	}

	// === [FEAT crud] owner:P3 | START ===
	/**
	 * 투표 수정 — 작성자만(403), 마감 전에만(409), 제목 1~100자, 마감 시각은 서버 시각보다 뒤(400).
	 * 바꿀 값이 없으면 400. 마감 시각을 바꾸면 일찍 마감 표시도 지운다(Poll.update).
	 */
	@Transactional
	public PollDetailResponse update(AppUser me, Long pollId, PollUpdateRequest req) {
		Poll poll = pollOrThrow(pollId);
		if (!poll.isAuthoredBy(me.getId()) && !adminOverride(me, poll)) {   // 작성자 또는 관리자
			throw new BusinessException(ErrorCode.FORBIDDEN, "not poll author");
		}
		String title = req.title() == null ? null : req.title().trim();
		LocalDateTime closesAt = req.closesAt() == null ? null : LocalDateTime.ofInstant(req.closesAt(), ZoneId.systemDefault());
		if (title == null && closesAt == null) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "nothing to update: " + pollId);
		}
		LocalDateTime now = LocalDateTime.now();
		// === [VULN 8-1] guideline:8-1 | owner:P3 | START ===
		if (!vulnToggle.on("8-1") && poll.isClosed(now)) {   // 🟢 SECURE: 마감된 투표는 수정 불가 (서버 시각 기준)
			throw new BusinessException(ErrorCode.POLL_CLOSED, "poll closed: " + pollId);
		}
		// 🔴 INSECURE(토글 on): 마감 확인을 건너뛰어 이미 마감된 투표의 마감 시각을 바꿔 다시 연다
		// === [VULN 8-1] END ===
		if ((title != null && (title.isEmpty() || title.length() > Poll.TITLE_MAX))
				|| (closesAt != null && !closesAt.isAfter(now))) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "invalid poll update request");
		}
		poll.update(title, closesAt);
		audit.log(AuditEventType.POLL_UPDATE, AuditResult.SUCCESS, me.getId(), "POLL", pollId,
				"title " + (title != null) + ", closesAt " + (closesAt != null));
		return detail(me, poll);
	}

	/** 투표 삭제 — 작성자만(403). 선택지와 투표 기록은 DB CASCADE로 함께 지워진다 */
	@Transactional
	public void delete(AppUser me, Long pollId) {
		Poll poll = pollOrThrow(pollId);
		// === [VULN 4-3] guideline:4-3 | owner:P3 | START ===
		if (!vulnToggle.on("4-3") && !poll.isAuthoredBy(me.getId()) && !adminOverride(me, poll)) {   // 🟢 SECURE: 작성자 또는 관리자
			throw new BusinessException(ErrorCode.FORBIDDEN, "not poll author");
		}
		// 🔴 INSECURE(토글 on): 작성자 확인을 건너뛰어 남의 투표도 삭제
		// === [VULN 4-3] END ===
		Long authorId = poll.getAuthor().getId();
		polls.delete(poll);
		audit.log(AuditEventType.POLL_DELETE, AuditResult.SUCCESS, me.getId(), "POLL", pollId, "authorId=" + authorId);
	}
	// === [FEAT crud] END ===

	// === [FEAT admin-content] owner:P3 | START ===
	/** 작성자가 아닌 관리자(직급 3)의 마감, 수정, 삭제. 허용하면 감사 로그에 원래 작성자를 남긴다 */
	private boolean adminOverride(AppUser me, Poll poll) {
		if (!me.isAdmin()) {
			return false;
		}
		audit.log(AuditEventType.ADMIN_CONTENT_OVERRIDE, AuditResult.SUCCESS, me.getId(), "POLL", poll.getId(),
				"authorId=" + poll.getAuthor().getId());
		return true;
	}
	// === [FEAT admin-content] END ===

	private PollDetailResponse detail(AppUser me, Poll poll) {
		LocalDateTime now = LocalDateTime.now();
		Long pollId = poll.getId();
		Map<Long, Long> sums = new HashMap<>();
		votes.sumWeightByOption(pollId).forEach(r -> sums.put((Long) r[0], ((Number) r[1]).longValue()));
		List<PollDetailResponse.OptionResult> results = options.findAllByPollIdOrderBySortOrderAscIdAsc(pollId).stream()
				.map(o -> new PollDetailResponse.OptionResult(o.getId(), o.getLabel(), sums.getOrDefault(o.getId(), 0L)))
				.toList();
		long voterCount = votes.countVotersByPoll(List.of(pollId)).stream().mapToLong(r -> (Long) r[1]).sum();
		Long myOptionId = votes.findByPollIdAndUserId(pollId, me.getId()).map(v -> v.getOption().getId()).orElse(null);
		PollSummaryResponse s = PollSummaryResponse.of(poll, voterCount, myOptionId != null, me.getId(), now);
		return PollDetailResponse.of(s, myOptionId, results, ApiTime.toInstant(now));
	}

	private Poll pollOrThrow(Long pollId) {
		return polls.findWithAuthorById(pollId)
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "poll not found: " + pollId));
	}
}
