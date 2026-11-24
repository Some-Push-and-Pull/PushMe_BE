package com.rookies6.DoQFlowAI.service;

import com.rookies6.DoQFlowAI.dto.response.DocumentSummaryResponse;
import com.rookies6.DoQFlowAI.dto.response.PageResponse;
import com.rookies6.DoQFlowAI.entity.DocumentStatus;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * [VULN 1-2] 실습 전용 — labSort 값을 ORDER BY에 그대로 이어붙인 네이티브 쿼리.
 * 리뷰 반영: 실제 문서 테이블·API 계약과 분리해, 고정 샘플 데이터에 대해서만 실행한다.
 * 토글 OFF이거나 labSort가 없으면 호출되지 않는다.
 */
@Component
@Transactional(readOnly = true)
public class DocumentListNativeQuery {

	@PersistenceContext
	private EntityManager em;

	public PageResponse<DocumentSummaryResponse> listSampleUnsafe(String labSort) {
		// 고정 샘플 3행 (실제 문서 아님). ORDER BY 부분만 입력값을 그대로 쓴다.
		String sql = "select id, name from ("
				+ " select 1 as id, 'sample-alpha' as name"
				+ " union all select 2, 'sample-bravo'"
				+ " union all select 3, 'sample-charlie'"
				+ ") lab_sample order by " + labSort;   // 🔴 INSECURE: ORDER BY 주입 (샘플 한정)

		@SuppressWarnings("unchecked")
		List<Object[]> rows = em.createNativeQuery(sql).getResultList();
		List<DocumentSummaryResponse> content = rows.stream()
				.map(r -> new DocumentSummaryResponse(
						((Number) r[0]).longValue(), (String) r[1], null, 0,
						DocumentStatus.EMPTY, false, null, null))
				.toList();
		return new PageResponse<>(content, 0, content.size(), content.size());
	}
}