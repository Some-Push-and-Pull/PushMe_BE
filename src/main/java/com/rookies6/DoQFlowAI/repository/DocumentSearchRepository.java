// 소유: P2
package com.rookies6.DoQFlowAI.repository;

import com.rookies6.DoQFlowAI.entity.Document;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * 문서 검색 < API 57 > 전용 조회. 기존 DocumentRepository와 문서 목록 API 8은 건드리지 않는다.
 *
 * <p>읽기 조건은 DocumentRepository.findAccessible()과 같은 모양(등록자 또는 초대 수락)을 유지한다.
 * pattern은 서비스에서 소문자 변환과 %, _, ! 이스케이프를 마친 값이다 (escape 문자 '!')
 */
public interface DocumentSearchRepository extends Repository<Document, Long> {

	@EntityGraph(attributePaths = "uploadedBy")
	@Query(value = """
			select d from Document d
			 where (d.uploadedBy.id = :userId
			        or exists (select 1 from DocumentPermission p
			                    where p.document = d
			                      and p.user.id = :userId
			                      and p.status = com.rookies6.DoQFlowAI.entity.PermissionStatus.ACCEPTED))
			   and (lower(d.name) like :pattern escape '!'
			        or lower(coalesce(d.description, '')) like :pattern escape '!')
			""",
			countQuery = """
			select count(d) from Document d
			 where (d.uploadedBy.id = :userId
			        or exists (select 1 from DocumentPermission p
			                    where p.document = d
			                      and p.user.id = :userId
			                      and p.status = com.rookies6.DoQFlowAI.entity.PermissionStatus.ACCEPTED))
			   and (lower(d.name) like :pattern escape '!'
			        or lower(coalesce(d.description, '')) like :pattern escape '!')
			""")
	Page<Document> searchAccessible(@Param("userId") Long userId, @Param("pattern") String pattern, Pageable pageable);

	/** [VULN 1-3] 실습 전용 — 읽기 조건 없이 전체 문서 검색. 토글 OFF이면 호출되지 않는다 */
	@EntityGraph(attributePaths = "uploadedBy")
	@Query(value = """
			select d from Document d
			 where lower(d.name) like :pattern escape '!'
			    or lower(coalesce(d.description, '')) like :pattern escape '!'
			""",
			countQuery = """
			select count(d) from Document d
			 where lower(d.name) like :pattern escape '!'
			    or lower(coalesce(d.description, '')) like :pattern escape '!'
			""")
	Page<Document> searchAll(@Param("pattern") String pattern, Pageable pageable);
}
