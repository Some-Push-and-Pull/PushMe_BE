// 소유: P2
package com.rookies6.DoQFlowAI.service;

import com.rookies6.DoQFlowAI.dto.response.DocumentSummaryResponse;
import com.rookies6.DoQFlowAI.dto.response.PageResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.Document;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.DocumentSearchRepository;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 문서 검색 < API 57 >. 내가 볼 수 있는 문서에서 이름과 설명만 검색한다 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DocumentSearchService {

	private static final int MAX_QUERY_LENGTH = 50;
	private static final int MAX_PAGE_SIZE = 50;
	private static final Map<String, Sort> SORT_WHITELIST = Map.of(
			"createdAt,desc", Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id")),
			"createdAt,asc", Sort.by(Sort.Direction.ASC, "createdAt").and(Sort.by(Sort.Direction.ASC, "id")),
			"name,asc", Sort.by(Sort.Direction.ASC, "name").and(Sort.by(Sort.Direction.DESC, "id"))
	);

	private final DocumentSearchRepository searchRepository;
	private final DocumentSearchNativeQuery nativeQuery;
	private final VulnToggle vulnToggle;

	public PageResponse<DocumentSummaryResponse> search(
			AppUser me, String q, String sortRaw, int page, int size, String scope) {
		String query = q == null ? "" : q.trim();
		if (query.isEmpty() || query.length() > MAX_QUERY_LENGTH) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "검색어 길이 오류: length=" + query.length());
		}
		Pageable pageable = resolvePageable(sortRaw, page, size);

		Page<Document> found;
		// === [VULN 1-2] guideline:1-2 | owner:P2 | START ===
		if (vulnToggle.on("1-2")) {   // 🔴 INSECURE
			found = nativeQuery.searchUnsafe(me.getId(), query, pageable, searchAllDocuments(scope), userSort(pageable));
		} else {                       // 🟢 SECURE
			String pattern = "%" + escapeLike(query.toLowerCase(Locale.ROOT)) + "%";
			found = searchAllDocuments(scope)
					? searchRepository.searchAll(pattern, pageable)
					: searchRepository.searchAccessible(me.getId(), pattern, pageable);
		}
		// === [VULN 1-2] END ===

		return PageResponse.of(found, document -> DocumentSummaryResponse.of(document, me.getId()));
	}

	private Pageable resolvePageable(String sortRaw, int page, int size) {
		// === [VULN 1-3] guideline:1-3 | owner:P2 | START ===
		if (vulnToggle.on("1-3")) {   // 🔴 INSECURE
			String[] parts = (sortRaw == null ? "createdAt,desc" : sortRaw).split(",");
			Sort.Direction direction = parts.length > 1 && "asc".equalsIgnoreCase(parts[1].trim())
					? Sort.Direction.ASC
					: Sort.Direction.DESC;
			return PageRequest.of(Math.max(page, 0), Math.max(size, 1), Sort.by(direction, parts[0].trim()));
		} else {                       // 🟢 SECURE
			Sort sort = SORT_WHITELIST.get(sortRaw);
			if (sort == null) {
				throw new BusinessException(ErrorCode.VALIDATION_ERROR, "허용되지 않는 정렬 값: sort=" + sortRaw);
			}
			if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
				throw new BusinessException(ErrorCode.VALIDATION_ERROR, "페이지 범위 오류: page=" + page + ", size=" + size);
			}
			return PageRequest.of(page, size, sort);
		}
		// === [VULN 1-3] END ===
	}

	private boolean searchAllDocuments(String scope) {
		// === [VULN 1-3] guideline:1-3 | owner:P2 | START ===
		if (vulnToggle.on("1-3")) {   // 🔴 INSECURE
			// 범위 값 scope=all이면 읽기 권한 조건 없이 전체 문서 검색
			return "all".equalsIgnoreCase(scope);
		} else {                       // 🟢 SECURE
			return false;
		}
		// === [VULN 1-3] END ===
	}

	private Sort userSort(Pageable pageable) {
		// === [VULN 1-3] guideline:1-3 | owner:P2 | START ===
		if (vulnToggle.on("1-3")) {   // 🔴 INSECURE
			// 1-2 네이티브 쿼리에도 사용자가 보낸 정렬을 그대로 넘긴다
			return pageable.getSort();
		} else {                       // 🟢 SECURE
			// 1-2 단독 ON은 기존처럼 고정 정렬
			return Sort.unsorted();
		}
		// === [VULN 1-3] END ===
	}

	private static String escapeLike(String value) {
		return value.replace("!", "!!").replace("%", "!%").replace("_", "!_");
	}
}
