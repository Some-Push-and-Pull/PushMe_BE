// 소유: P1 본영
package com.rookies6.DoQFlowAI.repository;

import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.UserRole;
import com.rookies6.DoQFlowAI.entity.UserStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * 관리자 사용자 관리 목록 < API 39 >
 *
 * <p>기존 AppUserRepository를 고치지 않으려고 관리자 목록 검색만 따로 둔다. 조회만 한다.
 * 조건이 null이면 그 조건은 걸지 않는다. q는 이름 부분 일치.
 */
public interface AdminUserRepository extends Repository<AppUser, Long> {

	@Query("""
			select u from AppUser u
			where u.role = :role
			  and (:status is null or u.status = :status)
			  and (:rank is null or u.rankLevel = :rank)
			  and (:q is null or u.name like concat('%', :q, '%'))
			""")
	Page<AppUser> search(@Param("role") UserRole role,
			@Param("status") UserStatus status,
			@Param("rank") Integer rank,
			@Param("q") String q,
			Pageable pageable);
}
