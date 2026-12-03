// 소유: P2
package com.rookies6.DoQFlowAI.repository;

import com.rookies6.DoQFlowAI.entity.BoardComment;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BoardCommentRepository extends JpaRepository<BoardComment, Long> {

	List<BoardComment> findAllByPostIdOrderByCreatedAtAscIdAsc(Long postId);

	long countByPostId(Long postId);
}
