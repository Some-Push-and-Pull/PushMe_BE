// 소유: P4 현준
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

import com.rookies6.DoQFlowAI.dto.request.PollCreateRequest;
import com.rookies6.DoQFlowAI.dto.request.PollUpdateRequest;
import com.rookies6.DoQFlowAI.dto.request.PollVoteRequest;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.AuditEventType;
import com.rookies6.DoQFlowAI.entity.Poll;
import com.rookies6.DoQFlowAI.entity.PollOption;
import com.rookies6.DoQFlowAI.entity.PollVote;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.PollOptionRepository;
import com.rookies6.DoQFlowAI.repository.PollRepository;
import com.rookies6.DoQFlowAI.repository.PollVoteRepository;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

/** 투표 단위 테스트 < API 48~52 > — 기본은 토글 OFF, 일부는 1-3, 8-1 ON */
class PollServiceTest {

	private PollRepository polls;
	private PollOptionRepository options;
	private PollVoteRepository votes;
	private AuditService audit;
	private VulnToggle vulnToggle;
	private PollService service;
	private AppUser author;
	private AppUser voter;
	private Poll open;
	private Poll closed;
	private PollOption openOpt;
	private PollOption closedOpt;

	@BeforeEach
	void setUp() {
		polls = mock(PollRepository.class);
		options = mock(PollOptionRepository.class);
		votes = mock(PollVoteRepository.class);
		audit = mock(AuditService.class);
		vulnToggle = mock(VulnToggle.class);
		service = new PollService(polls, options, votes, audit, vulnToggle);
		author = user(1L, "author@example.com");
		voter = user(2L, "voter@example.com");
		open = poll(10L, LocalDateTime.now().plusDays(1));
		closed = poll(20L, LocalDateTime.now().minusDays(1));
		openOpt = option(100L, open, "A");
		closedOpt = option(200L, closed, "B");
		when(votes.findByPollIdAndUserId(anyLong(), anyLong())).thenReturn(Optional.empty());
	}

	private AppUser user(long id, String email) {
		AppUser u = AppUser.builder().email(email).passwordHash("x").name(email.substring(0, 3)).rankLevel(1).build();
		ReflectionTestUtils.setField(u, "id", id);
		return u;
	}

	private Poll poll(long id, LocalDateTime closesAt) {
		Poll p = Poll.of(author, "제목", closesAt);
		ReflectionTestUtils.setField(p, "id", id);
		when(polls.findWithAuthorById(id)).thenReturn(Optional.of(p));
		return p;
	}

	private PollOption option(long id, Poll p, String label) {
		PollOption o = PollOption.of(p, label, 0);
		ReflectionTestUtils.setField(o, "id", id);
		when(options.findWithPollById(id)).thenReturn(Optional.of(o));
		return o;
	}

	private PollCreateRequest create(List<String> labels, Instant closesAt) {
		return new PollCreateRequest("점심 메뉴", labels, closesAt);
	}

	private static BusinessException thrown(Runnable r) {
		try {
			r.run();
		} catch (BusinessException e) {
			return e;
		}
		throw new AssertionError("BusinessException expected");
	}

	@Test
	void createSavesPollAndOptions() {
		when(polls.save(any(Poll.class))).thenAnswer(inv -> {
			Poll p = inv.getArgument(0);
			ReflectionTestUtils.setField(p, "id", 30L);
			return p;
		});
		var result = service.create(author, create(List.of(" 한식 ", "양식"), Instant.now().plus(2, ChronoUnit.HOURS)));
		assertThat(result).containsEntry("pollId", 30L);
		ArgumentCaptor<PollOption> saved = ArgumentCaptor.forClass(PollOption.class);
		verify(options, org.mockito.Mockito.times(2)).save(saved.capture());
		assertThat(saved.getAllValues()).extracting(PollOption::getLabel).containsExactly("한식", "양식");
		verify(audit).log(eq(AuditEventType.POLL_CREATE), any(), eq(1L), eq("POLL"), eq(30L), any());
	}

	@Test
	void createRejectsDuplicateLabelsAndPastDeadline() {
		Instant future = Instant.now().plus(1, ChronoUnit.HOURS);
		assertThat(thrown(() -> service.create(author, create(List.of("A", "A"), future))).getErrorCode())
				.isEqualTo(ErrorCode.VALIDATION_ERROR);
		assertThat(thrown(() -> service.create(author, create(List.of("A", "B"), Instant.now().minus(1, ChronoUnit.HOURS))))
				.getErrorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR);
		verify(polls, never()).save(any());
	}

	@Test
	void voteSavesOneVote() {
		service.vote(voter, 10L, new PollVoteRequest(100L, 999));
		ArgumentCaptor<PollVote> saved = ArgumentCaptor.forClass(PollVote.class);
		verify(votes).save(saved.capture());
		assertThat(saved.getValue().getWeight()).isEqualTo(1);   // 토글 OFF 에서는 weight 무시
		verify(audit).log(eq(AuditEventType.POLL_VOTE), any(), eq(2L), eq("POLL"), eq(10L), any());
	}

	@Test
	void voteAfterCloseIs409() {
		assertThat(thrown(() -> service.vote(voter, 20L, new PollVoteRequest(200L, null))).getErrorCode())
				.isEqualTo(ErrorCode.POLL_CLOSED);
		verify(votes, never()).save(any());
	}

	@Test
	void secondVoteIs409() {
		when(votes.existsByPollIdAndUserId(10L, 2L)).thenReturn(true);
		assertThat(thrown(() -> service.vote(voter, 10L, new PollVoteRequest(100L, null))).getErrorCode())
				.isEqualTo(ErrorCode.ALREADY_VOTED);
		verify(votes, never()).save(any());
	}

	@Test
	void optionOfAnotherPollIsRejected() {
		assertThat(thrown(() -> service.vote(voter, 10L, new PollVoteRequest(200L, null))).getErrorCode())
				.isEqualTo(ErrorCode.VALIDATION_ERROR);
	}

	@Test
	void onlyAuthorCanClose() {
		assertThat(thrown(() -> service.close(voter, 10L)).getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN);
		service.close(author, 10L);
		assertThat(open.isClosedEarly()).isTrue();
		assertThat(thrown(() -> service.close(author, 10L)).getErrorCode()).isEqualTo(ErrorCode.POLL_CLOSED);
	}

	@Test
	void unknownPollIs404() {
		when(polls.findWithAuthorById(99L)).thenReturn(Optional.empty());
		assertThatThrownBy(() -> service.get(voter, 99L)).isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
	}

	@Test
	void vuln13OnAcceptsOptionOfAnotherPoll() {
		when(vulnToggle.on("1-3")).thenReturn(true);
		service.vote(voter, 10L, new PollVoteRequest(200L, null));
		verify(votes).save(any(PollVote.class));
	}

	@Test
	void vuln81OnVotesAfterCloseWithWeight() {
		when(vulnToggle.on("8-1")).thenReturn(true);
		service.vote(voter, 20L, new PollVoteRequest(200L, 100));
		ArgumentCaptor<PollVote> saved = ArgumentCaptor.forClass(PollVote.class);
		verify(votes).save(saved.capture());
		assertThat(saved.getValue().getWeight()).isEqualTo(100);
	}

	// === [FEAT crud] owner:P3 | START ===
	private static Instant inHours(long hours) {
		return Instant.now().plus(hours, ChronoUnit.HOURS);
	}

	@Test
	void updateByAuthorChangesTitleAndDeadline() {
		Instant newDeadline = inHours(48);
		service.update(author, 10L, new PollUpdateRequest("  저녁 메뉴 ", newDeadline));
		assertThat(open.getTitle()).isEqualTo("저녁 메뉴");
		assertThat(open.getClosesAt()).isAfter(LocalDateTime.now().plusHours(47));
		verify(audit).log(eq(AuditEventType.POLL_UPDATE), any(), eq(1L), eq("POLL"), eq(10L), any());
	}

	@Test
	void updateByOtherUserIs403() {
		assertThat(thrown(() -> service.update(voter, 10L, new PollUpdateRequest("남이 수정", null))).getErrorCode())
				.isEqualTo(ErrorCode.FORBIDDEN);
		assertThat(open.getTitle()).isEqualTo("제목");
	}

	@Test
	void updateClosedPollIs409() {
		assertThat(thrown(() -> service.update(author, 20L, new PollUpdateRequest(null, inHours(24)))).getErrorCode())
				.isEqualTo(ErrorCode.POLL_CLOSED);
	}

	@Test
	void updateRejectsPastDeadlineBlankTitleAndEmptyRequest() {
		assertThat(thrown(() -> service.update(author, 10L, new PollUpdateRequest(null, inHours(-1)))).getErrorCode())
				.isEqualTo(ErrorCode.VALIDATION_ERROR);
		assertThat(thrown(() -> service.update(author, 10L, new PollUpdateRequest("   ", null))).getErrorCode())
				.isEqualTo(ErrorCode.VALIDATION_ERROR);
		assertThat(thrown(() -> service.update(author, 10L, new PollUpdateRequest(null, null))).getErrorCode())
				.isEqualTo(ErrorCode.VALIDATION_ERROR);
	}

	@Test
	void vuln81OnReopensClosedPollByNewDeadline() {
		when(vulnToggle.on("8-1")).thenReturn(true);
		open.closeNow();   // 작성자가 일찍 마감한 투표
		service.update(author, 10L, new PollUpdateRequest(null, inHours(24)));
		assertThat(open.isClosed(LocalDateTime.now())).isFalse();

		service.update(author, 20L, new PollUpdateRequest(null, inHours(24)));   // 마감 시각이 지난 투표
		assertThat(closed.isClosed(LocalDateTime.now())).isFalse();
	}

	@Test
	void deleteByAuthorDeletesPoll() {
		service.delete(author, 10L);
		verify(polls).delete(open);
		verify(audit).log(eq(AuditEventType.POLL_DELETE), any(), eq(1L), eq("POLL"), eq(10L), eq("authorId=1"));
	}

	@Test
	void deleteByOtherUserIs403() {
		assertThat(thrown(() -> service.delete(voter, 10L)).getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN);
		verify(polls, never()).delete(any(Poll.class));
	}

	@Test
	void vuln43OnOtherUserCanDelete() {
		when(vulnToggle.on("4-3")).thenReturn(true);
		service.delete(voter, 10L);
		verify(polls).delete(open);
	}
	// === [FEAT crud] END ===
	// === [FEAT admin-content] owner:P3 | START ===

	@Test
	void admin_canCloseUpdateAndDeleteOthersPoll() {
		AppUser admin = AppUser.builder().email("admin@example.com").passwordHash("x").name("adm").rankLevel(3).build();
		ReflectionTestUtils.setField(admin, "id", 9L);

		service.update(admin, 10L, new PollUpdateRequest("관리자 수정", null));
		service.close(admin, 10L);
		service.delete(admin, 10L);

		assertThat(open.getTitle()).isEqualTo("관리자 수정");
		assertThat(open.isClosedEarly()).isTrue();
		verify(polls).delete(open);
		verify(audit, org.mockito.Mockito.atLeastOnce()).log(eq(AuditEventType.ADMIN_CONTENT_OVERRIDE), any(), eq(9L),
				eq("POLL"), eq(10L), eq("authorId=1"));
	}
	// === [FEAT admin-content] END ===
}
