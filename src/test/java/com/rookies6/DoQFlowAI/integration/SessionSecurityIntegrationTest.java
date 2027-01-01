package com.rookies6.DoQFlowAI.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.repository.AppUserRepository;
import com.rookies6.DoQFlowAI.security.RefreshTokenCookie;
import com.rookies6.DoQFlowAI.service.AdminUserService;
import com.rookies6.DoQFlowAI.service.AiClientService;
import jakarta.servlet.http.Cookie;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

/**
 * Access Token 버전과 중복 로그인 통합 테스트 (4-2 OFF)
 *
 * 실제 MariaDB의 행 잠금까지 봐야 하므로 DB가 있을 때만 돈다 (다른 통합 테스트와 같은 환경변수).
 */
@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "DOQ_IT_DB_URL", matches = ".+")
class SessionSecurityIntegrationTest {

	private static final JsonMapper JSON = JsonMapper.builder().build();
	private static final String PASSWORD = "Passw0rd!2026";
	private static final int THREADS = 8;

	@DynamicPropertySource
	static void properties(DynamicPropertyRegistry registry) {
		registry.add("spring.datasource.url", () -> System.getenv("DOQ_IT_DB_URL"));
		registry.add("spring.datasource.username", () -> System.getenv("DOQ_IT_DB_USER"));
		registry.add("spring.datasource.password", () -> System.getenv("DOQ_IT_DB_PASSWORD"));
		// 테스트 전용 값. 실제 비밀값을 쓰지 않는다
		registry.add("jwt.secret", () -> "integration-test-secret-integration-test-secret");
		registry.add("ai.internal-key", () -> "integration-test-key");
	}

	private record Session(int status, String accessToken, String refreshToken) {
	}

	@MockitoBean
	AiClientService ai;

	@Autowired MockMvc mvc;
	@Autowired AppUserRepository users;
	@Autowired AdminUserService adminUsers;
	@Autowired JdbcTemplate jdbc;

	private String signUp() throws Exception {
		String email = "u-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
		assertThat(send("/auth/signup", Map.of("email", email, "password", PASSWORD, "name", "사원", "rankLevel", 1))
				.getStatus()).isEqualTo(201);
		return email;
	}

	private MockHttpServletResponse send(String path, Map<String, Object> body) throws Exception {
		return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(body)))
				.andReturn().getResponse();
	}

	private Session login(String email) throws Exception {
		MockHttpServletResponse response = send("/auth/login", Map.of("email", email, "password", PASSWORD));
		if (response.getStatus() != 200) {
			return new Session(response.getStatus(), null, null);
		}
		String cookie = response.getHeader(HttpHeaders.SET_COOKIE);
		return new Session(200,
				JSON.readTree(response.getContentAsString()).get("data").get("accessToken").asString(),
				cookie.substring((RefreshTokenCookie.NAME + "=").length(), cookie.indexOf(';')));
	}

	private int me(Session session) throws Exception {
		return mvc.perform(get("/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + session.accessToken()))
				.andReturn().getResponse().getStatus();
	}

	private int refresh(Session session) throws Exception {
		return mvc.perform(post("/auth/refresh").cookie(new Cookie(RefreshTokenCookie.NAME, session.refreshToken())))
				.andReturn().getResponse().getStatus();
	}

	private List<Session> loginTogether(List<String> emails) throws Exception {
		List<Callable<Session>> jobs = new ArrayList<>();
		emails.forEach(email -> jobs.add(() -> login(email)));
		List<Session> sessions = new ArrayList<>();
		ExecutorService pool = Executors.newFixedThreadPool(THREADS);
		try {
			for (Future<Session> done : pool.invokeAll(jobs)) {
				sessions.add(done.get());
			}
		} finally {
			pool.shutdown();
		}
		return sessions;
	}

	@Test
	@DisplayName("서로 다른 계정이 동시에 로그인해도 모두 성공한다 (교착 상태 없음)")
	void differentUsersCanLoginTogether() throws Exception {
		List<String> emails = new ArrayList<>();
		for (int i = 0; i < THREADS * 8; i++) {
			emails.add(signUp());
		}
		assertThat(loginTogether(emails)).extracting(Session::status).containsOnly(200);
	}

	@Test
	@DisplayName("같은 계정으로 동시에 로그인하면 하나만 남는다")
	void onlyOneSessionSurvives() throws Exception {
		String email = signUp();
		List<Session> sessions = loginTogether(java.util.Collections.nCopies(THREADS, email));

		assertThat(sessions).extracting(Session::status).containsOnly(200);
		int alive = 0;
		for (Session session : sessions) {
			alive += me(session) == 200 ? 1 : 0;
		}
		assertThat(alive).isEqualTo(1);
	}

	@Test
	@DisplayName("다시 로그인하면 첫 로그인의 Access Token과 재발급이 모두 401")
	void secondLoginEndsFirst() throws Exception {
		String email = signUp();
		Session first = login(email);
		Session second = login(email);

		assertThat(me(first)).isEqualTo(401);
		assertThat(refresh(first)).isEqualTo(401);
		assertThat(me(second)).isEqualTo(200);
		assertThat(refresh(second)).isEqualTo(200);
	}

	@Test
	@DisplayName("로그아웃하면 Refresh 쿠키를 보내지 않아도 Access Token이 끊긴다")
	void logoutEndsAccessToken() throws Exception {
		Session session = login(signUp());
		mvc.perform(post("/auth/logout").header(HttpHeaders.AUTHORIZATION, "Bearer " + session.accessToken()));
		assertThat(me(session)).isEqualTo(401);
	}

	@Test
	@DisplayName("정지했다가 풀어도 예전 Access Token은 다시 통하지 않고, 새 로그인은 된다")
	void suspendedTokenStaysDeadAfterUnsuspend() throws Exception {
		String email = signUp();
		String adminEmail = signUp();
		jdbc.update("update app_user set rank_level = 3, role = 'ADMIN' where email = ?", adminEmail);
		AppUser admin = users.findByEmail(adminEmail).orElseThrow();
		Session session = login(email);
		String userId = users.findByEmail(email).orElseThrow().getPublicId();

		adminUsers.suspend(admin, userId);
		assertThat(users.findByPublicId(userId).orElseThrow().isActive()).isFalse();
		assertThat(me(session)).isEqualTo(401);

		adminUsers.unsuspend(admin, userId);
		assertThat(me(session)).isEqualTo(401);
		assertThat(refresh(session)).isEqualTo(401);
		assertThat(me(login(email))).isEqualTo(200);
	}
}
