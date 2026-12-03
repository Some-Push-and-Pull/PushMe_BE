// 소유: P2
package com.rookies6.DoQFlowAI.repository;

import com.rookies6.DoQFlowAI.entity.DocumentShareLink;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentShareLinkRepository extends JpaRepository<DocumentShareLink, Long> {

	@EntityGraph(attributePaths = "document")
	Optional<DocumentShareLink> findByTokenHash(String tokenHash);

	List<DocumentShareLink> findByDocumentIdAndCreatedByIdOrderByIdDesc(Long documentId, Long createdById);

	Optional<DocumentShareLink> findByIdAndDocumentId(Long id, Long documentId);

	long countByDocumentId(Long documentId);
}
