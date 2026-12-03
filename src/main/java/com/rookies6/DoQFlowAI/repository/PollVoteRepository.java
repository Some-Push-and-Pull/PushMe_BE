// 소유: P4 현준
package com.rookies6.DoQFlowAI.repository;

import com.rookies6.DoQFlowAI.entity.PollVote;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** 투표 기록 < API 48~51 >. 득표수와 참여 인원은 저장하지 않고 매번 센다 */
public interface PollVoteRepository extends JpaRepository<PollVote, Long> {

	boolean existsByPollIdAndUserId(Long pollId, Long userId);

	/** 내 선택 (없으면 아직 투표 전) */
	Optional<PollVote> findByPollIdAndUserId(Long pollId, Long userId);

	/** 선택지별 득표수: [optionId, weight 합] */
	@Query("select v.option.id, sum(v.weight) from PollVote v where v.option.poll.id = :pollId group by v.option.id")
	List<Object[]> sumWeightByOption(@Param("pollId") Long pollId);

	/** 여러 투표의 참여 인원: [pollId, 사람 수] */
	@Query("select v.poll.id, count(distinct v.user.id) from PollVote v where v.poll.id in :pollIds group by v.poll.id")
	List<Object[]> countVotersByPoll(@Param("pollIds") Collection<Long> pollIds);

	/** 여러 투표 중 내가 참여한 투표 ID */
	@Query("select v.poll.id from PollVote v where v.user.id = :userId and v.poll.id in :pollIds")
	List<Long> findVotedPollIds(@Param("userId") Long userId, @Param("pollIds") Collection<Long> pollIds);
}
