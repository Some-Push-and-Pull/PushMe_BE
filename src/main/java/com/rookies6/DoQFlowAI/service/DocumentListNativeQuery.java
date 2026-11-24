package com.rookies6.DoQFlowAI.service;

import com.rookies6.DoQFlowAI.dto.request.DocumentListRequest;
import com.rookies6.DoQFlowAI.dto.response.DocumentSummaryResponse;
import com.rookies6.DoQFlowAI.dto.response.PageResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.Document;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * [VULN 1-2] 실습 전용 — sort 값을 ORDER BY에 그대로 이어붙인 네이티브 쿼리.
 * 조회 범위(내 문서 + 수락한 초대)는 안전 쿼리(findAccessible)와 같고, 정렬 부분만 입력값을 그대로 쓴다.
 * 토글 OFF에서는 호출되지 않는다 (DocumentController 분기에서만 호출).
 */
@Component
@Transactional(readOnly = true)
public class DocumentListNativeQuery {

	@PersistenceContext
	private EntityManager em;

	// findAccessible과 같은 권한 범위 (내 문서 OR 수락한 초대)
	private static final String SCOPE =
			" from document d " +
			" where d.uploaded_by = :userId " +
			"    or exists (select 1 from document_permission p " +
			"                where p.document_id = d.id and p.user_id = :userId and p.status = 'ACCEPTED') ";

	public PageResponse<DocumentSummaryResponse> listUnsafe(AppUser me, DocumentListRequest request) {
		Pageable pageable = request.toPageable();
		Long userId = me.getId();

		long total = ((Number) em.createNativeQuery("select count(*)" + SCOPE)
				.setParameter("userId", userId)
				.getSingleResult()).longValue();

		// 정렬 미지정 시 기본값, 지정되면 입력값을 그대로 사용
		String order = (request.sort() == null || request.sort().isBlank())
				? "created_at desc"
				: request.sort();

		// === [VULN 1-2] guideline:1-2 | owner:P1 | START ===
		// 🔴 INSECURE: sort 값을 그대로 이어붙인다 (ORDER BY 주입)
		String sql = "select d.*" + SCOPE + " order by " + order;
		// === [VULN 1-2] END ===

		@SuppressWarnings("unchecked")
		List<Document> content = em.createNativeQuery(sql, Document.class)
				.setParameter("userId", userId)
				.setFirstResult((int) pageable.getOffset())
				.setMaxResults(pageable.getPageSize())
				.getResultList();

		Page<Document> page = new PageImpl<>(content, pageable, total);
		return PageResponse.of(page, document -> DocumentSummaryResponse.of(document, userId));
	}
}