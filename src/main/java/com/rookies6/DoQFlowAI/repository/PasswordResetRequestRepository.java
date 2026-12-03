// 소유: P1 본영
package com.rookies6.DoQFlowAI.repository;

import com.rookies6.DoQFlowAI.entity.PasswordResetRequest;
import com.rookies6.DoQFlowAI.entity.PasswordResetStatus;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/** 비밀번호 초기화 요청 < API 33~35 >, 대기 건수는 관리자 통계(API 37)에서도 쓴다 */
public interface PasswordResetRequestRepository extends JpaRepository<PasswordResetRequest, Long> {

	boolean existsByUserIdAndStatus(Long userId, PasswordResetStatus status);

	@EntityGraph(attributePaths = "user")
	List<PasswordResetRequest> findByStatusIn(Collection<PasswordResetStatus> statuses, Sort sort);

	long countByStatus(PasswordResetStatus status);
}
