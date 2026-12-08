// 소유: P2
package com.rookies6.DoQFlowAI.repository;

import com.rookies6.DoQFlowAI.entity.CalendarEvent;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CalendarEventRepository extends JpaRepository<CalendarEvent, Long> {

	/** 기간과 겹치는 내 일정 + 팀 공개 일정 */
	@EntityGraph(attributePaths = {"owner", "document"})
	@Query("""
			select e from CalendarEvent e
			 where (e.owner.id = :userId
			        or e.visibility = com.rookies6.DoQFlowAI.entity.CalendarVisibility.TEAM)
			   and e.endAt >= :from
			   and e.startAt <= :to
			 order by e.startAt asc, e.id asc
			""")
	List<CalendarEvent> findVisibleInRange(
			@Param("userId") Long userId,
			@Param("from") LocalDateTime from,
			@Param("to") LocalDateTime to);

	// === [FEAT admin-content] owner:P3 | START ===
	/** 관리자 전용 — 기간과 겹치는 전체 일정(비공개 포함) */
	@EntityGraph(attributePaths = {"owner", "document"})
	@Query("""
			select e from CalendarEvent e
			 where e.endAt >= :from
			   and e.startAt <= :to
			 order by e.startAt asc, e.id asc
			""")
	List<CalendarEvent> findAllInRange(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
	// === [FEAT admin-content] END ===

	/** [VULN 1-3] 실습 전용 — 요청의 ownerId로 그 사람의 일정(비공개 포함) 조회. 토글 OFF이면 호출되지 않는다 */
	@EntityGraph(attributePaths = {"owner", "document"})
	@Query("""
			select e from CalendarEvent e
			 where e.owner.id = :ownerId
			   and e.endAt >= :from
			   and e.startAt <= :to
			 order by e.startAt asc, e.id asc
			""")
	List<CalendarEvent> findByOwnerInRange(
			@Param("ownerId") Long ownerId,
			@Param("from") LocalDateTime from,
			@Param("to") LocalDateTime to);
}
