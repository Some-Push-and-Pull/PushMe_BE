// 소유: P2
package com.rookies6.DoQFlowAI.repository;

import com.rookies6.DoQFlowAI.entity.DocumentComment;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentCommentRepository extends JpaRepository<DocumentComment, Long> {

	@EntityGraph(attributePaths = "author")
	List<DocumentComment> findByDocumentIdOrderByCreatedAtAscIdAsc(Long documentId);

	Optional<DocumentComment> findByIdAndDocumentId(Long id, Long documentId);
}
