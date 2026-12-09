// 소유: P2 승혁
package com.rookies6.DoQFlowAI.repository;

import com.rookies6.DoQFlowAI.entity.OrgUnit;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** 조직도 조직 < 명세 v2.19 4.3 > */
public interface OrgUnitRepository extends JpaRepository<OrgUnit, Long> {

	List<OrgUnit> findAllByOrderBySortOrderAscIdAsc();

	@Query("select count(u) > 0 from OrgUnit u where u.parent.id = :parentId")
	boolean existsChildOf(@Param("parentId") Long parentId);
}
