// 소유: P2
package com.rookies6.DoQFlowAI.service;

import com.rookies6.DoQFlowAI.entity.BoardPost;
import com.rookies6.DoQFlowAI.lab.UnsafeOrderBy;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * [VULN 1-2] 실습 전용 — 게시판 카테고리와 검색어를 WHERE 절에 그대로 이어붙인 네이티브 쿼리.
 * 토글 OFF이면 호출되지 않는다. 1-3이 함께 켜지면 정렬(sort)을 받는다.
 */
@Component
@Transactional(readOnly = true)
public class BoardPostNativeSearch {

	@PersistenceContext
	private EntityManager em;

	/** 1-3 정렬에 허용하는 게시글 속성과 칼럼 */
	private static final Map<String, String> SORT_COLUMNS = Map.of(
			"id", "id",
			"category", "category",
			"author", "author_id",
			"title", "title",
			"content", "content",
			"createdAt", "created_at",
			"updatedAt", "updated_at");

	// === [VULN 1-2] guideline:1-2 | owner:P2 | START ===
	public Page<BoardPost> searchUnsafe(String categoryRaw, String keyword, Pageable pageable, Sort sort) {
		String category = categoryRaw == null ? "" : categoryRaw.toUpperCase(Locale.ROOT);
		String where = " where p.category = '" + category + "'";   // 🔴 INSECURE: 카테고리 문자열 결합
		if (keyword != null && !keyword.isBlank()) {
			where += " and (p.title like '%" + keyword + "%' or p.content like '%" + keyword + "%')";   // 🔴 INSECURE: 검색어 문자열 결합
		}

		String orderBy = UnsafeOrderBy.toOrderBy(sort, "p", SORT_COLUMNS, "p.created_at desc, p.id desc");

		@SuppressWarnings("unchecked")
		List<BoardPost> rows = em.createNativeQuery(
				"select p.* from board_post p" + where
						+ " order by " + orderBy
						+ " limit " + pageable.getPageSize() + " offset " + pageable.getOffset(),
				BoardPost.class).getResultList();
		long total = ((Number) em.createNativeQuery("select count(*) from board_post p" + where)
				.getSingleResult()).longValue();
		return new PageImpl<>(rows, pageable, total);
	}
	// === [VULN 1-2] END ===
}
