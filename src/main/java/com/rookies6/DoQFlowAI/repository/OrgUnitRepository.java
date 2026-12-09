// 소유: P2 승혁
package com.rookies6.DoQFlowAI.repository;

import com.rookies6.DoQFlowAI.entity.OrgUnit;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** 조직도 조직 < 명세 v2.19 4.3 > */
public interface OrgUnitRepository extends JpaRepository<OrgUnit, Long> {

	List<OrgUnit> findAllByOrderBySortOrderAscIdAsc();

	boolean existsByParentId(Long parentId);
}
