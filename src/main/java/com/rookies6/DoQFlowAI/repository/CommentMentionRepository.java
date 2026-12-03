// 소유: P2
package com.rookies6.DoQFlowAI.repository;

import com.rookies6.DoQFlowAI.entity.CommentMention;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CommentMentionRepository extends JpaRepository<CommentMention, Long> {

	/** 댓글 목록 응답의 멘션 이름과 직급. user를 fetch join해 댓글 수만큼 쿼리가 더 나가지 않게 한다 */
	@Query("""
			select m from CommentMention m
			  join fetch m.user
			 where m.comment.id in :commentIds
			 order by m.id asc
			""")
	List<CommentMention> findByCommentIdsWithUser(@Param("commentIds") Collection<Long> commentIds);
}
