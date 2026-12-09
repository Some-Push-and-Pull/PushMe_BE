// 소유: P2 승혁
package com.rookies6.DoQFlowAI.lab;

import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.data.domain.Sort;

/**
 * [VULN 1-2][VULN 1-3] 실습 전용 — 1-2 네이티브 쿼리에 1-3 정렬을 붙일 때 쓰는 ORDER BY 조립.
 * 식별자 모양이 아니면 400, 허용 칼럼에 없으면 1-3 단독 ON과 같이 서버 오류로 끝난다.
 * 두 번호를 함께 켰을 때만 생기는 ORDER BY 주입을 막는다 (명세 v2.19 3.3)
 */
public final class UnsafeOrderBy {

	private static final Pattern IDENT = Pattern.compile("^[A-Za-z][A-Za-z0-9_]{0,63}$");

	private UnsafeOrderBy() {
	}

	public static String toOrderBy(Sort sort, String alias, Map<String, String> columns, String fallback) {
		if (sort == null || sort.isUnsorted()) {
			return fallback;
		}
		return sort.stream()
				.map(order -> {
					String property = order.getProperty();
					if (!IDENT.matcher(property).matches()) {
						throw new BusinessException(ErrorCode.VALIDATION_ERROR, "sort property: " + property);
					}
					String column = columns.get(property);
					if (column == null) {
						throw new IllegalArgumentException("No property '" + property + "' found for sort");
					}
					return alias + "." + column + (order.isAscending() ? " asc" : " desc");
				})
				.collect(Collectors.joining(", "));
	}
}
