// 소유: P2
package com.rookies6.DoQFlowAI.repository;

import com.rookies6.DoQFlowAI.entity.BoardPost;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BoardPostRepository extends JpaRepository<BoardPost, Long> {
}
