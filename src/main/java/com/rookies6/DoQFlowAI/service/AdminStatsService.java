// 소유: P1 본영
package com.rookies6.DoQFlowAI.service;

import com.rookies6.DoQFlowAI.dto.response.AdminStatsResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.PasswordResetStatus;
import com.rookies6.DoQFlowAI.entity.UserRole;
import com.rookies6.DoQFlowAI.entity.UserStatus;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.AdminStatsRepository;
import com.rookies6.DoQFlowAI.repository.PasswordResetRequestRepository;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 관리자 운영 콘솔 현황 통계 < API 37 > — 기존 데이터를 세기만 한다(새 테이블 없음) */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminStatsService {

	static final int WEEKLY_DAYS = 7;

	private final AdminStatsRepository statsRepository;
	private final PasswordResetRequestRepository resetRequests;
	private final AdminGuard adminGuard;
	private final VulnToggle vulnToggle;

	public AdminStatsResponse stats(AppUser me) {
		// === [VULN 3-4] guideline:3-4 | owner:P1 | START ===
		if (!vulnToggle.on("3-4")) {   // 🟢 SECURE: 서버에서 관리자 역할 확인 (일반 계정은 403)
			adminGuard.requireAdmin(me);
		}
		// 🔴 INSECURE(토글 on): 화면 메뉴만 숨기고 서버는 역할을 확인하지 않아 일반 계정도 200
		// === [VULN 3-4] END ===
		return new AdminStatsResponse(
				statsRepository.countUsers(UserRole.USER, UserStatus.WITHDRAWN),
				statsRepository.countDocuments(),
				statsRepository.countVersionsSince(LocalDateTime.now().minusDays(WEEKLY_DAYS)),
				resetRequests.countByStatus(PasswordResetStatus.PENDING));
	}
}
