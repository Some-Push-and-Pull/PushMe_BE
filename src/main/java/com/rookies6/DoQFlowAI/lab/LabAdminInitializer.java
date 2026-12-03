// 소유: P1 본영
package com.rookies6.DoQFlowAI.lab;

import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.UserRole;
import com.rookies6.DoQFlowAI.repository.AppUserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 로컬 lab 전용 관리자 계정 생성기.
 * <ul>
 *   <li>lab 프로필에서만 뜬다. 운영(prod·production)에서는 빈이 만들어지지 않는다.</li>
 *   <li>admin@pushme.md 가 없을 때만 만든다(role ADMIN, rankLevel 1).</li>
 *   <li>같은 이메일이 일반 USER로 이미 있으면 경고만 남기고 승격하지 않는다.</li>
 *   <li>비밀번호는 환경변수 LAB_ADMIN_PASSWORD, 없으면 FAKE-LAB 더미 값. 비밀번호는 로그에 남기지 않는다.</li>
 *   <li>Flyway에 넣지 않는다. AWS 운영 계정은 배포 담당이 BCrypt 해시로 직접 넣는다.</li>
 * </ul>
 */
@Slf4j
@Component
@Profile("lab & !prod & !production")
@RequiredArgsConstructor
public class LabAdminInitializer implements ApplicationRunner {

	static final String ADMIN_EMAIL = "admin@pushme.md";

	private final AppUserRepository appUserRepository;
	private final PasswordEncoder passwordEncoder;

	@Value("${LAB_ADMIN_PASSWORD:FAKE-LAB-Admin1234!}")
	private String adminPassword;

	@Override
	@Transactional
	public void run(ApplicationArguments args) {
		appUserRepository.findByEmail(ADMIN_EMAIL).ifPresentOrElse(
				existing -> {
					if (!existing.isAdmin()) {
						log.warn("[lab] {} 계정이 일반 사용자로 이미 있음. 관리자로 승격하지 않음", ADMIN_EMAIL);
					}
				},
				() -> {
					appUserRepository.save(AppUser.builder()
							.email(ADMIN_EMAIL)
							.passwordHash(passwordEncoder.encode(adminPassword))
							.name("관리자")
							.rankLevel(1)
							.role(UserRole.ADMIN)
							.build());
					log.info("[lab] 관리자 계정 생성: {}", ADMIN_EMAIL);
				});
	}
}
