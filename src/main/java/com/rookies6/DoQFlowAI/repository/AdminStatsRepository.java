// 소유: P1 본영
package com.rookies6.DoQFlowAI.repository;

import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.UserRole;
import com.rookies6.DoQFlowAI.entity.UserStatus;
import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * 관리자 통계 전용 집계 쿼리 < API 37 >
 *
 * <p>숫자만 센다. 기존 리포지토리(AppUserRepository, DocumentVersionRepository)를 고치지 않으려고
 * 통계용 쿼리를 여기에 따로 모았다. 조회만 하고 저장 메서드는 없다(Repository 상속).
 */
public interface AdminStatsRepository extends Repository<AppUser, Long> {

	/** 일반 사용자 계정 수 — role USER, 탈퇴 제외(정상과 정지 포함), 관리자 계정 제외 */
	@Query("select count(u) from AppUser u where u.role = :role and u.status <> :excluded")
	long countUsers(@Param("role") UserRole role, @Param("excluded") UserStatus excluded);

	/** 전체 문서 수 */
	@Query("select count(d) from Document d")
	long countDocuments();

	/** 기간 안에 올라온 버전 수 (새 문서의 첫 버전 포함) */
	@Query("select count(v) from DocumentVersion v where v.createdAt >= :since")
	long countVersionsSince(@Param("since") LocalDateTime since);
}
