// 소유: P2
package com.rookies6.DoQFlowAI.repository;

import com.rookies6.DoQFlowAI.entity.BoardCategory;
import com.rookies6.DoQFlowAI.entity.BoardPost;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BoardPostRepository extends JpaRepository<BoardPost, Long> {

	/** 카테고리와 검색어를 바인딩해 조회한 뒤 페이징한다. 대소문자 구분은 컬럼 콜레이션(utf8mb4_unicode_ci)을 따른다 */
	@EntityGraph(attributePaths = "author")
	@Query(value = """
			select p from BoardPost p
			where p.category = :category
			  and (:keyword is null
			       or p.title like concat('%', :keyword, '%')
			       or p.content like concat('%', :keyword, '%'))
			""",
			countQuery = """
			select count(p) from BoardPost p
			where p.category = :category
			  and (:keyword is null
			       or p.title like concat('%', :keyword, '%')
			       or p.content like concat('%', :keyword, '%'))
			""")
	Page<BoardPost> search(
			@Param("category") BoardCategory category,
			@Param("keyword") String keyword,
			Pageable pageable);
}
