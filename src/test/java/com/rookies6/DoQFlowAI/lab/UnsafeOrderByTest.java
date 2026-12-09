// 소유: P2 승혁
package com.rookies6.DoQFlowAI.lab;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;

/** 1-2와 1-3 동시 ON 정렬 조립 < 명세 v2.19 3.3 > */
class UnsafeOrderByTest {

	private static final Map<String, String> COLUMNS = Map.of("name", "name", "createdAt", "created_at");
	private static final String FALLBACK = "d.created_at desc, d.id desc";

	private static String orderBy(Sort sort) {
		return UnsafeOrderBy.toOrderBy(sort, "d", COLUMNS, FALLBACK);
	}

	@Test
	void unsorted_usesFallback() {
		assertThat(orderBy(Sort.unsorted())).isEqualTo(FALLBACK);
		assertThat(orderBy(null)).isEqualTo(FALLBACK);
	}

	@Test
	void allowedProperty_mapsToColumn() {
		assertThat(orderBy(Sort.by(Sort.Direction.ASC, "name"))).isEqualTo("d.name asc");
		assertThat(orderBy(Sort.by(Sort.Direction.DESC, "createdAt"))).isEqualTo("d.created_at desc");
	}

	@Test
	void sqlFragment_400() {
		assertThatThrownBy(() -> orderBy(Sort.by("name desc limit 1 --")))
				.isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).getErrorCode())
				.isEqualTo(ErrorCode.VALIDATION_ERROR);
		assertThatThrownBy(() -> orderBy(Sort.by("없는필드")))
				.isInstanceOf(BusinessException.class);
	}

	@Test
	void unknownIdentifier_serverError() {
		assertThatThrownBy(() -> orderBy(Sort.by("title")))
				.isInstanceOf(IllegalArgumentException.class)
				.isNotInstanceOf(BusinessException.class);
	}
}
