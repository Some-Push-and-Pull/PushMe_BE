// 소유: P2
package com.rookies6.DoQFlowAI.service;

import com.rookies6.DoQFlowAI.entity.Document;
import com.rookies6.DoQFlowAI.lab.UnsafeOrderBy;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * [VULN 1-2] 실습 전용 — 문서 검색어를 WHERE 절에 그대로 이어붙인 네이티브 쿼리.
 * 토글 OFF이면 호출되지 않는다. 1-3이 함께 켜지면 전체 범위(all)와 정렬(sort)을 받는다.
 */
@Component
@Transactional(readOnly = true)
public class DocumentSearchNativeQuery {

	@PersistenceContext
	private EntityManager em;

	/** 1-3 정렬에 허용하는 문서 속성과 칼럼 */
	private static final Map<String, String> SORT_COLUMNS = Map.of(
			"id", "id",
			"name", "name",
			"description", "description",
			"uploadedBy", "uploaded_by",
			"currentVersionNo", "current_version_no",
			"status", "status",
			"createdAt", "created_at",
			"updatedAt", "updated_at");

	// === [VULN 1-2] guideline:1-2 | owner:P2 | START ===
	public Page<Document> searchUnsafe(Long userId, String q, Pageable pageable, boolean all, Sort sort) {
		String access = all ? " where 1=1"
				: " where (d.uploaded_by = " + userId
				+ " or exists (select 1 from document_permission p where p.document_id = d.id"
				+ " and p.user_id = " + userId + " and p.status = 'ACCEPTED'))";
		String where = access
				+ " and (d.name like '%" + q + "%' or d.description like '%" + q + "%')";   // 🔴 INSECURE: 검색어 문자열 결합
		String orderBy = UnsafeOrderBy.toOrderBy(sort, "d", SORT_COLUMNS, "d.created_at desc, d.id desc");

		@SuppressWarnings("unchecked")
		List<Document> rows = em.createNativeQuery(
				"select d.* from document d" + where
						+ " order by " + orderBy
						+ " limit " + pageable.getPageSize() + " offset " + pageable.getOffset(),
				Document.class).getResultList();
		long total = ((Number) em.createNativeQuery("select count(*) from document d" + where)
				.getSingleResult()).longValue();
		return new PageImpl<>(rows, pageable, total);
	}
	// === [VULN 1-2] END ===
}
