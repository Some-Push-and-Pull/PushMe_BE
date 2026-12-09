// 소유: P2 승혁
package com.rookies6.DoQFlowAI.repository;

import com.rookies6.DoQFlowAI.entity.OrgMember;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** 조직도 구성원 < 명세 v2.19 4.3 > */
public interface OrgMemberRepository extends JpaRepository<OrgMember, Long> {

	@Query("select m from OrgMember m join fetch m.user join fetch m.unit order by m.sortOrder asc, m.id asc")
	List<OrgMember> findAllWithUserAndUnit();

	@Query("""
			select m from OrgMember m join fetch m.unit u
			 where m.user.id = :userId
			 order by u.sortOrder asc, u.id asc, m.id asc
			""")
	List<OrgMember> findAllByUserIdWithUnit(@Param("userId") Long userId);

	boolean existsByUnitId(Long unitId);

	boolean existsByUnitIdAndUserId(Long unitId, Long userId);

	Optional<OrgMember> findByUnitIdAndUserId(Long unitId, Long userId);
}
