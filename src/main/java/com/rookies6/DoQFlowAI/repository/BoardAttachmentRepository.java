// 소유: P2
package com.rookies6.DoQFlowAI.repository;

import com.rookies6.DoQFlowAI.entity.BoardAttachment;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BoardAttachmentRepository extends JpaRepository<BoardAttachment, Long> {

	List<BoardAttachment> findAllByPostIdOrderByIdAsc(Long postId);

	long countByPostId(Long postId);
}
