// === [FEAT cms] owner:P3 | START ===
package com.rookies6.DoQFlowAI.repository;

import com.rookies6.DoQFlowAI.entity.BoardComment;
import com.rookies6.DoQFlowAI.entity.BoardPost;
import com.rookies6.DoQFlowAI.entity.CalendarEvent;
import com.rookies6.DoQFlowAI.entity.DocumentComment;
import com.rookies6.DoQFlowAI.entity.Poll;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import java.util.Collection;
import java.util.List;
import org.springframework.data.repository.query.Param;

/**
 * 운영 관리 > 콘텐츠 관리 목록 조회 전용 (관리자 API)
 *
 * <p>기존 게시판, 댓글, 투표, 캘린더 저장소를 고치지 않으려고 관리 목록 검색만 따로 모았다
 * (AdminStatsRepository와 같은 방식). 조회만 하고 저장, 삭제 메서드는 없다.
 * 전부 최신순이고, keyword가 null이면 검색 조건을 걸지 않는다. 작성자(댓글은 게시글, 문서도)는 목록에 그리므로 함께 읽는다.
 */
public interface OpsContentRepository extends Repository<BoardPost, Long> {

	/** 게시글(전 카테고리, 공지 포함) — 제목 또는 본문 부분 일치 */
	@Query(value = """
			select p from BoardPost p join fetch p.author
			where (:keyword is null
			       or p.title like concat('%', :keyword, '%')
			       or p.content like concat('%', :keyword, '%'))
			order by p.createdAt desc, p.id desc
			""",
			countQuery = """
			select count(p) from BoardPost p
			where (:keyword is null
			       or p.title like concat('%', :keyword, '%')
			       or p.content like concat('%', :keyword, '%'))
			""")
	Page<BoardPost> searchPosts(@Param("keyword") String keyword, Pageable pageable);

	/** 게시판 댓글 — 본문 부분 일치 */
	@Query(value = """
			select c from BoardComment c join fetch c.author join fetch c.post
			where (:keyword is null or c.body like concat('%', :keyword, '%'))
			order by c.createdAt desc, c.id desc
			""",
			countQuery = """
			select count(c) from BoardComment c
			where (:keyword is null or c.body like concat('%', :keyword, '%'))
			""")
	Page<BoardComment> searchBoardComments(@Param("keyword") String keyword, Pageable pageable);

	/** 문서 댓글 — 본문 부분 일치 */
	@Query(value = """
			select c from DocumentComment c join fetch c.author join fetch c.document
			where (:keyword is null or c.body like concat('%', :keyword, '%'))
			order by c.createdAt desc, c.id desc
			""",
			countQuery = """
			select count(c) from DocumentComment c
			where (:keyword is null or c.body like concat('%', :keyword, '%'))
			""")
	Page<DocumentComment> searchDocumentComments(@Param("keyword") String keyword, Pageable pageable);

	/** 투표 — 제목 부분 일치 */
	@Query(value = """
			select p from Poll p join fetch p.author
			where (:keyword is null or p.title like concat('%', :keyword, '%'))
			order by p.createdAt desc, p.id desc
			""",
			countQuery = """
			select count(p) from Poll p
			where (:keyword is null or p.title like concat('%', :keyword, '%'))
			""")
	Page<Poll> searchPolls(@Param("keyword") String keyword, Pageable pageable);

	/** 일정(비공개 포함 전체) — 제목 부분 일치 */
	@Query(value = """
			select e from CalendarEvent e join fetch e.owner
			where (:keyword is null or e.title like concat('%', :keyword, '%'))
			order by e.createdAt desc, e.id desc
			""",
			countQuery = """
			select count(e) from CalendarEvent e
			where (:keyword is null or e.title like concat('%', :keyword, '%'))
			""")
	Page<CalendarEvent> searchEvents(@Param("keyword") String keyword, Pageable pageable);

	/** 여러 게시글의 댓글 수: [postId, 댓글 수] */
	@Query("select c.post.id, count(c) from BoardComment c where c.post.id in :postIds group by c.post.id")
	List<Object[]> countCommentsByPost(@Param("postIds") Collection<Long> postIds);

	/** 여러 투표의 참여 인원: [pollId, 사람 수] */
	@Query("select v.poll.id, count(distinct v.user.id) from PollVote v where v.poll.id in :pollIds group by v.poll.id")
	List<Object[]> countVotersByPoll(@Param("pollIds") Collection<Long> pollIds);
}
// === [FEAT cms] END ===
