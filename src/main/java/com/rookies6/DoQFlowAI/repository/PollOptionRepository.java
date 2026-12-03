// 소유: P4 현준
package com.rookies6.DoQFlowAI.repository;

import com.rookies6.DoQFlowAI.entity.PollOption;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/** 투표 선택지 < API 49~51 > */
public interface PollOptionRepository extends JpaRepository<PollOption, Long> {

	List<PollOption> findAllByPollIdOrderBySortOrderAscIdAsc(Long pollId);

	/** 투표하기에서 선택지가 그 투표에 속하는지 보려고 투표를 함께 읽는다 */
	@EntityGraph(attributePaths = "poll")
	Optional<PollOption> findWithPollById(Long id);
}
