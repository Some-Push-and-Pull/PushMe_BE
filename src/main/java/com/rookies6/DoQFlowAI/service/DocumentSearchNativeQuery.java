// 소유: P2
package com.rookies6.DoQFlowAI.service;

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
 * [VULN 1-2] 실습 전용 — 문서 검색어를 WHERE 절에 그대로 이어붙인 네이티브 쿼리.
 * 토글 OFF이면 호출되지 않는다.
 */
@Component
@Transactional(readOnly = true)
public class DocumentSearchNativeQuery {

	@PersistenceContext
	private EntityManager em;

	// === [VULN 1-2] guideline:1-2 | owner:P2 | START ===
	public Page<Document> searchUnsafe(Long userId, String q, Pageable pageable) {
		String where = " where (d.uploaded_by = " + userId
				+ " or exists (select 1 from document_permission p where p.document_id = d.id"
				+ " and p.user_id = " + userId + " and p.status = 'ACCEPTED'))"
				+ " and (d.name like '%" + q + "%' or d.description like '%" + q + "%')";   // 🔴 INSECURE: 검색어 문자열 결합

		@SuppressWarnings("unchecked")
		List<Document> rows = em.createNativeQuery(
				"select d.* from document d" + where
						+ " order by d.created_at desc, d.id desc"
						+ " limit " + pageable.getPageSize() + " offset " + pageable.getOffset(),
				Document.class).getResultList();
		long total = ((Number) em.createNativeQuery("select count(*) from document d" + where)
				.getSingleResult()).longValue();
		return new PageImpl<>(rows, pageable, total);
	}
	// === [VULN 1-2] END ===
}
