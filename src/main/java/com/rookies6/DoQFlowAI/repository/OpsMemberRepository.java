// === [FEAT members] owner:P3 | START ===
package com.rookies6.DoQFlowAI.repository;

import com.rookies6.DoQFlowAI.entity.AppUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * 운영 관리 > 사원 조회 목록 (팀장 이상, 읽기 전용)
 *
 * <p>기존 AppUserRepository를 고치지 않으려고 따로 둔다. 관리자(직급 3)는 목록에서 뺀다.
 * keyword가 null이면 전체, 아니면 이름 부분 일치. 최근 가입순.
 */
public interface OpsMemberRepository extends Repository<AppUser, Long> {

	@Query(value = """
			select u from AppUser u
			where u.rankLevel < 3
			  and (:keyword is null or u.name like concat('%', :keyword, '%'))
			order by u.createdAt desc, u.id desc
			""",
			countQuery = """
			select count(u) from AppUser u
			where u.rankLevel < 3
			  and (:keyword is null or u.name like concat('%', :keyword, '%'))
			""")
	Page<AppUser> search(@Param("keyword") String keyword, Pageable pageable);
}
// === [FEAT members] END ===
