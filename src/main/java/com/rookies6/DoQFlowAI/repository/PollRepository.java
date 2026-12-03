// 소유: P4 현준
package com.rookies6.DoQFlowAI.repository;

import com.rookies6.DoQFlowAI.entity.Poll;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** 투표 < API 48~52 >. 목록은 작성자 이름을 같이 그리므로 작성자를 함께 읽는다. 마감 판정 기준 시각은 서버 시각(now) */
public interface PollRepository extends JpaRepository<Poll, Long> {

	/** 진행 중: 일찍 마감하지 않았고 마감 시각이 지나지 않음 */
	@EntityGraph(attributePaths = "author")
	List<Poll> findAllByClosedEarlyFalseAndClosesAtAfterOrderByCreatedAtDescIdDesc(LocalDateTime now);

	/** 마감: 일찍 마감했거나 마감 시각이 지남 */
	@EntityGraph(attributePaths = "author")
	@Query("select p from Poll p where p.closedEarly = true or p.closesAt <= :now order by p.createdAt desc, p.id desc")
	List<Poll> findClosed(@Param("now") LocalDateTime now);

	/** 내가 만든 투표 */
	@EntityGraph(attributePaths = "author")
	List<Poll> findAllByAuthorIdOrderByCreatedAtDescIdDesc(Long authorId);

	@EntityGraph(attributePaths = "author")
	Optional<Poll> findWithAuthorById(Long id);
}
