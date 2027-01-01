package com.rookies6.DoQFlowAI.security;

import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.AppUserRepository;
import jakarta.servlet.DispatcherType;
import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.CacheControlHeadersWriter;
import org.springframework.security.web.header.writers.DelegatingRequestMatcherHeaderWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * 시큐리티 설정 — 공용 파일. 경로 규칙을 바꿀 때는 팀에 공유한다.
 *
 * <p>토큰 기반 무상태 API다. 세션·폼로그인·CSRF 토큰을 모두 끈다.
 * Access Token은 Authorization 헤더로만 받으므로 일반 API는 CSRF 대상이 아니다.
 *
 * <p><b>단, Refresh Token은 HttpOnly 쿠키로 오간다(RefreshTokenCookie).</b> 쿠키는 브라우저가 자동으로
 * 붙이므로 /auth/refresh·/auth/logout은 원칙적으로 CSRF 대상이다. 여기서는 CSRF 토큰 대신
 * 쿠키의 SameSite=Strict로 막는다. 쿠키 속성을 완화하거나(SameSite=None 등) 다른 출처에서
 * 호출하게 되면 이 전제가 깨지므로 CSRF 토큰을 다시 켜야 한다.
 *
 * <p><b>비밀번호 해시는 BCrypt여야 한다.</b> Spring Security 7 자료들이 Argon2를 권하지만
 * app_user.password_hash가 CHAR(60)이고 이는 BCrypt 출력 길이에 정확히 맞춘 것이다.
 * Argon2 해시는 95자를 넘어 들어가지 않는다. 인코더를 바꾸려면 스키마부터 V2로 바꿔야 한다.
 *
 * <p><b>/internal/** 은 denyAll이다.</b> Backend → AI Module 전용 경로이고
 * 외부에서 열릴 이유가 없다. Nginx에서도 막지만 두 겹으로 둔다 (02 §6).
 */
@Configuration
public class SecurityConfig {

	/** 인증 없이 열리는 경로. 그 외는 전부 인증이 필요하다 */
	private static final String[] PUBLIC_PATHS = {
			"/auth/signup",
			"/auth/login",
			"/auth/refresh",
			"/actuator/health",
			"/actuator/info",
			// === [FEAT account] owner:P1 | START ===
			// 비밀번호 초기화 요청(로그인 없이 이메일로 요청). 승인과 목록은 관리자 API(/ops/reset-requests/**)라 공개하지 않는다.
			// 메일을 보내지 않는 관리자 승인 방식이라 lab과 AWS 모두 같은 동작이다
			"/auth/reset-requests",
			// === [FEAT account] END ===
			// [FEAT share-login] owner:P3 공유 링크(/share/**)는 로그인 필수로 바뀌어 여기서 뺐다. 4-4 ON일 때만 아래 [VULN 4-4] 블록이 공개한다
	};

	private final JwtProvider jwtProvider;
	private final AppUserRepository users;
	private final RestAuthenticationEntryPoint authenticationEntryPoint;
	private final RestAccessDeniedHandler accessDeniedHandler;
	private final List<String> allowedOrigins;
	// === [VULN 4-3] guideline:4-3 | owner:P3 | START ===
	private final VulnToggle vulnToggle;
	// === [VULN 4-3] END ===

	public SecurityConfig(JwtProvider jwtProvider,
			AppUserRepository users,
			RestAuthenticationEntryPoint authenticationEntryPoint,
			RestAccessDeniedHandler accessDeniedHandler,
			@Value("${app.cors.allowed-origins:}") String allowedOrigins,
			// === [VULN 4-3] guideline:4-3 | owner:P3 | START ===
			VulnToggle vulnToggle) {
			// === [VULN 4-3] END ===

		this.jwtProvider = jwtProvider;
		this.users = users;
		this.authenticationEntryPoint = authenticationEntryPoint;
		this.accessDeniedHandler = accessDeniedHandler;
		this.allowedOrigins = Arrays.stream(allowedOrigins.split(","))
				.map(String::trim)
				.filter(s -> !s.isEmpty())
				.toList();
		// === [VULN 4-3] guideline:4-3 | owner:P3 | START ===
		this.vulnToggle = vulnToggle;
		// === [VULN 4-3] END ===
	}

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		http
				.csrf(csrf -> csrf.disable())
				.cors(cors -> cors.configurationSource(corsConfigurationSource()))
				.httpBasic(basic -> basic.disable())
				.formLogin(form -> form.disable())
				.logout(logout -> logout.disable())
				.sessionManagement(session ->
						session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				// === [VULN 4-3] guideline:4-3 | owner:P3 | START ===
				// 🔴 ON: 캐시 헤더를 떼서 중요정보 응답이 캐시 가능 상태가 됨 / 🟢 OFF: 기본 no-cache,no-store 재적용
				.headers(headers -> headers
						.cacheControl(cache -> cache.disable())
						.addHeaderWriter(new DelegatingRequestMatcherHeaderWriter(
								req -> !vulnToggle.on("4-3"),
								new CacheControlHeadersWriter())))
				// === [VULN 4-3] END ===
				.authorizeHttpRequests(auth -> auth
						// 순서가 중요하다. 구체적인 규칙이 anyRequest보다 먼저 와야 한다
						//
						// ASYNC·ERROR는 외부 요청이 아니라 컨테이너가 같은 요청을 이어서 돌리는 내부 디스패치다.
						// Spring Security 6부터 인가 필터가 모든 디스패치 타입에 걸리는데, JwtAuthFilter는
						// OncePerRequestFilter라 ASYNC 재디스패치를 건너뛴다(shouldNotFilterAsyncDispatch 기본 true).
						// 그래서 SseEmitter를 반환하는 POST /ai/chat이 끝나며 재디스패치될 때
						// SecurityContext가 빈 채로 인가만 돌아 거부되고, 이미 SSE 헤더가 나간 뒤라
						// EntryPoint가 401을 쓰지 못해 "response is already committed"로 터진다.
						// ERROR도 같다. /error 포워딩이 PUBLIC_PATHS에 없어 같은 경로로 막힌다.
						// 최초 REQUEST 디스패치에서 이미 인가를 통과한 요청만 여기로 오므로 permitAll이 안전하다
						.dispatcherTypeMatchers(DispatcherType.ASYNC, DispatcherType.ERROR).permitAll()
						.requestMatchers("/internal/**").denyAll()
						.requestMatchers(PUBLIC_PATHS).permitAll()
						// === [VULN 4-4] guideline:4-4 | owner:P3 | START ===
						// 🔴 ON: content-open 보조 경로를 인증 없이 공개 / 🟢 OFF: 매처가 false라 anyRequest().authenticated()에 걸림
						.requestMatchers(req -> vulnToggle.on("4-4") && req.getRequestURI().endsWith("/content-open")).permitAll()
						// === [VULN 4-4] END ===
						// === [VULN 4-4] guideline:4-4 | owner:P2 | START ===
						// 🔴 ON: 게시판 API(/board/**)를 인증 없이 공개 / 🟢 OFF: 매처가 false라 인증 필요
						.requestMatchers(req -> vulnToggle.on("4-4")
								&& (req.getRequestURI().equals(req.getContextPath() + "/board")
										|| req.getRequestURI().startsWith(req.getContextPath() + "/board/"))).permitAll()
						// === [VULN 4-4] END ===
						// === [VULN 4-4] guideline:4-4 | owner:P3 | START ===
						// 🔴 ON: 공유 링크(/share/**)를 로그인 없이 공개 / 🟢 OFF: 매처가 false라 로그인한 활성 계정만
						.requestMatchers(req -> vulnToggle.on("4-4")
								&& req.getRequestURI().startsWith(req.getContextPath() + "/share/")).permitAll()
						// === [VULN 4-4] END ===
						// === [VULN 1-5] guideline:1-5 | owner:LEAD | START ===
						// 🔴 ON: /auth/go 리다이렉트를 인증 없이 공개 (피싱 링크) / 🟢 OFF: 매처가 false라 인증 필요(컨트롤러는 404)
						.requestMatchers(req -> vulnToggle.on("1-5") && req.getRequestURI().endsWith("/auth/go")).permitAll()
						// === [VULN 1-5] END ===
						.anyRequest().authenticated())
				.exceptionHandling(ex -> ex
						// 필터 단계의 401·403도 컨트롤러와 같은 오류 봉투로 내린다
						.authenticationEntryPoint(authenticationEntryPoint)
						.accessDeniedHandler(accessDeniedHandler))
				.addFilterBefore(new JwtAuthFilter(jwtProvider, users, vulnToggle),
						UsernamePasswordAuthenticationFilter.class);

		return http.build();
	}

	/** app_user.password_hash가 CHAR(60) — BCrypt 출력 길이다. 위 주석 참고 */
	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	/**
	 * 허용 출처는 app.cors.allowed-origins(환경변수 CORS_ORIGINS)에서 읽는다.
	 *
	 * <p>allowCredentials는 false다. Refresh Token 쿠키를 쓰지만 화면과 API가 같은 출처(Nginx,
	 * 로컬은 Vite 프록시)라 CORS 요청이 아니고, 켜면 와일드카드 출처를 쓸 수 없게 된다.
	 * 화면을 다른 출처에 두게 되면 allowCredentials=true + 출처 명시 + 쿠키 SameSite=None이 한 묶음으로 필요하다.
	 *
	 * <p>X-Trace-Id를 노출해 프론트가 오류 신고 시 traceId를 함께 전달할 수 있게 한다.
	 */
	@Bean
	CorsConfigurationSource corsConfigurationSource() {
		CorsConfiguration config = new CorsConfiguration();
		// === [VULN 1-5] guideline:1-5 | owner:LEAD | START ===
		if (vulnToggle.on("1-5")) {   // 🔴 INSECURE
			// 모든 출처 허용 + 자격증명 전송 허용 (기준 문서 1-5: Access-Control-Allow-Origin * / Allow-Credentials true 금지)
			// 임의 사이트의 스크립트가 쿠키(Refresh Token)를 실어 /auth/refresh를 호출할 수 있다
			config.setAllowedOriginPatterns(List.of("*"));
			config.setAllowCredentials(true);
			config.setAllowedHeaders(List.of("*"));
		} else {                       // 🟢 SECURE (원본 그대로)
			config.setAllowedOrigins(allowedOrigins);
			config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
			config.setAllowCredentials(false);
		}
		// === [VULN 1-5] END ===

        // === [FEAT account] owner:P1 | START ===
        // PUT 추가: 비밀번호 변경 PUT /account/password (#49). 없으면 브라우저 요청이 CORS 403 (#93)
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        // === [FEAT account] END ===

		config.setExposedHeaders(List.of("X-Trace-Id"));
		config.setMaxAge(3600L);

		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/**", config);
		return source;
	}
}