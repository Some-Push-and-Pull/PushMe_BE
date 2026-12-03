package com.rookies6.DoQFlowAI.config;

import com.rookies6.DoQFlowAI.security.AccountStatusInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

// === [FEAT account] owner:P1 | START ===
/**
 * AccountStatusInterceptor 등록. 공통 WebMvcConfig를 건드리지 않으려고 파일을 따로 둔다.
 *
 * <p>/auth/** 는 제외한다. 로그인·재발급은 AuthService.ensureActive가 이미 막고,
 * 정지된 사용자의 로그아웃 요청은 그대로 처리돼야 하기 때문이다.
 * 경로 패턴에는 context-path(/api)가 붙지 않는다.
 */
@Configuration
@RequiredArgsConstructor
public class AccountStatusWebConfig implements WebMvcConfigurer {

	private final AccountStatusInterceptor accountStatusInterceptor;

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		registry.addInterceptor(accountStatusInterceptor)
				.addPathPatterns("/**")
				.excludePathPatterns("/auth/**");
	}
}
// === [FEAT account] END ===
