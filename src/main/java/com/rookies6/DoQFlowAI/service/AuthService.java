package com.rookies6.DoQFlowAI.service;

import com.rookies6.DoQFlowAI.dto.request.LoginRequest;
import com.rookies6.DoQFlowAI.dto.request.SignupRequest;
import com.rookies6.DoQFlowAI.dto.request.TokenRequest;
import com.rookies6.DoQFlowAI.dto.response.SignupResponse;
import com.rookies6.DoQFlowAI.dto.response.TokenResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.RefreshToken;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.EmailDuplicatedException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.exception.InvalidCredentialsException;
import com.rookies6.DoQFlowAI.exception.UserNotFoundException;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.AppUserRepository;
import com.rookies6.DoQFlowAI.repository.RefreshTokenRepository;
import com.rookies6.DoQFlowAI.security.JwtProvider;

import java.nio.charset.StandardCharsets;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;

import org.springframework.beans.factory.annotation.Value;

import com.rookies6.DoQFlowAI.entity.AuditEventType;
import com.rookies6.DoQFlowAI.entity.AuditResult;
import com.rookies6.DoQFlowAI.exception.AccountLockedException;

/** 인증 < API 4.1~4.4 > */
@Service
@Transactional(readOnly = true)
public class AuthService {

	private final AppUserRepository users;
	private final PasswordEncoder passwordEncoder;
	private final RefreshTokenRepository tokens;
	private final JwtProvider jwtProvider;
	private final LoginAttemptService loginAttempt;
	private final AuditService audit;
	private final long refreshExpirationMillis;
	private final SignupKeyPolicy signupKeyPolicy;
	private final VulnToggle vulnToggle;

	public AuthService(AppUserRepository users,
					   RefreshTokenRepository tokens,
					   PasswordEncoder passwordEncoder,
					   JwtProvider jwtProvider,
					   LoginAttemptService loginAttempt,
					   AuditService audit,
					   @Value("${jwt.refresh-expiration}") long refreshExpirationMillis,
					   SignupKeyPolicy signupKeyPolicy,
					   VulnToggle vulnToggle) {
		this.users = users;
		this.tokens = tokens;
		this.passwordEncoder = passwordEncoder;
		this.jwtProvider = jwtProvider;
		this.loginAttempt = loginAttempt;
		this.audit = audit;
		this.refreshExpirationMillis = refreshExpirationMillis;
		this.signupKeyPolicy = signupKeyPolicy;
		this.vulnToggle = vulnToggle;
	}

	/**
	 * 회원가입 < API 4.1 >
	 *
	 * <p>팀장 가입은 서버의 가입 키 검증을 먼저 통과해야 한다.
	 *
	 * @return 3-3 ON일 때만 uuid. OFF면 이미 있는 이메일과 구분되지 않게 항상 null
	 */
	@Transactional
	public SignupResponse signup(SignupRequest req) {
		// === [VULN 4-5] guideline:4-5 | owner:P2 | START ===
		if (vulnToggle.on("4-5")) {   // 🔴 INSECURE
			// 가입 키 검증 생략, 요청 rankLevel만으로 팀장 가입 허용
		} else {                       // 🟢 SECURE (원본 그대로)
			signupKeyPolicy.validate(req.rankLevel(), req.signupKey());
		}
		// === [VULN 4-5] END ===
		if (users.existsByEmail(req.email())) {
			// === [VULN 3-3] guideline:3-3 | owner:P2 | START ===
			if (vulnToggle.on("3-3")) {   // 🔴 INSECURE: 409로 답해 가입 여부가 드러난다
				throw new EmailDuplicatedException("email=" + req.email());
			}
			// 🟢 SECURE: 새 계정을 만들지 않고 가입 성공과 같은 응답을 한다. 응답 시간도 같게 해시를 한 번 만든다
			passwordEncoder.encode(req.password());
			return null;
			// === [VULN 3-3] END ===
		}

		AppUser user = AppUser.builder()
				.email(req.email())
				.passwordHash(passwordEncoder.encode(req.password()))
				.name(req.name())
				.rankLevel(req.rankLevel())
				.build();

		users.save(user);
		return vulnToggle.on("3-3") ? SignupResponse.of(user) : null;   // 3-3: OFF면 uuid도 내보내지 않는다
	}

	/**
	 * 로그인 < API 4.2 >
	 *
	 * <p>미가입과 비밀번호 불일치에 같은 예외를 쓴다. 응답이 갈리면
	 * 그 이메일이 가입돼 있는지 확인하는 수단이 된다.
	 *
	 * <p>감사 로그의 detail에는 마스킹한 이메일만 넣는다. 비밀번호는 넣지 않는다.
	 *
	 * <p><b>READ_COMMITTED여야 한다.</b> 기본(REPEATABLE READ)이면 예전 토큰을 지울 때 빈 자리까지 잠가,
	 * 다른 사용자가 동시에 로그인하며 토큰을 넣을 때 교착 상태가 되어 500이 난다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public TokenResponse login(LoginRequest req) {
		String masked = AuditService.maskEmail(req.email());

		AppUser user = users.findByEmail(req.email()).orElse(null);
		if (user == null) {
			// 행위자를 특정할 수 없다. actorUserId는 null
			audit.log(AuditEventType.LOGIN_FAILURE, AuditResult.FAILURE,
					null, null, null, "no such email: " + masked);
			// === [VULN 6-2] guideline:6-2 | owner:P2 | START ===
			if (vulnToggle.on("6-2")) {   // 🔴 INSECURE
				// 미가입이면 404, 비밀번호 불일치는 401로 응답이 갈려 가입 여부 유추 가능
				throw new UserNotFoundException("no such email");
			}
			// 🟢 SECURE (원본 그대로)
			throw new InvalidCredentialsException("no such email");
			// === [VULN 6-2] END ===
		}

		try {
			loginAttempt.checkLocked(user);
		} catch (AccountLockedException e) {
			audit.log(AuditEventType.LOGIN_FAILURE, AuditResult.FAILURE,
					user.getId(), "APP_USER", user.getId(), "account locked: " + masked);
			throw e;
		}

		if (!passwordEncoder.matches(req.password(), user.getPasswordHash())) {
			loginAttempt.recordFailure(user.getId());
			audit.log(AuditEventType.LOGIN_FAILURE, AuditResult.FAILURE,
					user.getId(), "APP_USER", user.getId(), "password mismatch: " + masked);
			throw new InvalidCredentialsException("password mismatch: userId=" + user.getId());
		}

		// === [FEAT account] owner:P1 | START ===
		// 비밀번호가 맞아도 탈퇴 또는 정지 계정은 토큰을 내주지 않는다
		if (!user.isActive()) {
			audit.log(AuditEventType.LOGIN_FAILURE, AuditResult.FAILURE,
					user.getId(), "APP_USER", user.getId(), "inactive account(" + user.getStatus() + "): " + masked);
		}
		ensureActive(user);
		// === [FEAT account] END ===

		loginAttempt.recordSuccess(user);
		audit.log(AuditEventType.LOGIN_SUCCESS, AuditResult.SUCCESS,
				user.getId(), "APP_USER", user.getId(), "login: " + masked);
		// === [VULN 4-2] guideline:4-2 | owner:P2 | START ===
		// 🔴 INSECURE(토글 on): 예전 로그인을 끊지 않아 같은 계정으로 여러 곳에서 동시에 쓸 수 있다
		if (!vulnToggle.on("4-2")) {   // 🟢 SECURE: 새로 로그인하면 예전 로그인의 Access, Refresh Token을 모두 끊는다
			users.bumpTokenVersion(user.getPublicId());   // 감사 로그 뒤에 (행 잠금)
			tokens.deleteAllByUserId(user.getId());
		}
		// === [VULN 4-2] END ===
		return issueTokens(user);
	}

	/**
	 * Access Token과 Refresh Token을 함께 발급한다.
	 *
	 * <p>Refresh Token은 JWT가 아니라 임의 문자열이다. 원문은 응답으로만 주고
	 * DB에는 SHA-256 해시를 넣는다. token_hash가 CHAR(64)인 이유다.
	 */
	private TokenResponse issueTokens(AppUser user) {
		// === [FEAT account] owner:P1 | START ===
		// 토큰 재발급(refresh)도 여기를 지나므로, 탈퇴 또는 정지 뒤에는 새 토큰이 나가지 않는다
		ensureActive(user);
		// === [FEAT account] END ===
		String accessToken = createAccessToken(user);
		String refreshToken = randomToken();

		tokens.save(RefreshToken.builder()
				.user(user)
				.tokenHash(sha256(refreshToken))
				.expiresAt(LocalDateTime.now().plusNanos(refreshExpirationMillis * 1_000_000))
				.build());

		return TokenResponse.of(accessToken, refreshToken, user);
	}

	// === [FEAT account] owner:P1 | START ===
	/**
	 * 계정 상태 확인. 탈퇴 계정은 미가입과 같은 응답(401 INVALID_CREDENTIALS)으로 숨기고,
	 * 정지 계정은 비밀번호가 확인된 뒤에만 이 메서드에 오므로 정지 사실을 알려준다(403).
	 */
	private static void ensureActive(AppUser user) {
		switch (user.getStatus()) {
			case ACTIVE -> { }
			case SUSPENDED -> throw new BusinessException(ErrorCode.ACCOUNT_SUSPENDED,
					"suspended account: userId=" + user.getId());
			default -> throw new InvalidCredentialsException(
					"inactive account(" + user.getStatus() + "): userId=" + user.getId());
		}
	}
	// === [FEAT account] END ===

	/** 버전은 엔티티가 아니라 DB에서 읽는다. 같은 트랜잭션에서 올렸으면 엔티티에는 예전 값이 남아 있다 */
	private String createAccessToken(AppUser user) {
		return jwtProvider.createAccessToken(user.getPublicId(),
				users.findTokenVersion(user.getPublicId()).orElse(0));
	}

	/** 256비트 난수. 예측 가능한 값이면 남의 세션을 만들어낼 수 있다 */
	private static String randomToken() {
		byte[] bytes = new byte[32];
		new SecureRandom().nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	private static String sha256(String raw) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256")
					.digest(raw.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("SHA-256 not available", e);
		}
	}

	/**
	 * 토큰 재발급 < API 4.3 >
	 *
	 * <p><b>재사용 탐지.</b> 이미 폐기된 토큰이 다시 들어오면 탈취로 보고
	 * 그 사용자의 Refresh Token을 전부 폐기한다. 공격자가 훔친 토큰을 쓰는 순간
	 * 정상 사용자도 같이 로그아웃되어 탈취를 인지하게 된다.
	 *
	 * <p>없는 토큰·만료·폐기를 모두 401로 통일한다. 구분해 응답하면
	 * 토큰이 존재하는지 확인하는 수단이 된다.
	 *
	 * <p><b>401을 던져도 롤백하지 않는다.</b> 재사용 탐지의 전부 폐기(revokeAllByUserId) 뒤에 예외를 던지므로,
	 * 롤백하면 폐기가 취소되어 공격자의 토큰이 살아남는다. 다른 401(없는 토큰·만료)은 DB를 바꾸기 전에 던진다.
	 */
	@Transactional(noRollbackFor = BusinessException.class)
	public TokenResponse refresh(TokenRequest req) {
		RefreshToken token = tokens.findByTokenHash(sha256(req.refreshToken()))
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "unknown refresh token"));

		// === [VULN 4-2] guideline:4-2 | owner:P2 | START ===
		if (vulnToggle.on("4-2")) {   // 🔴 INSECURE
			// 폐기 확인, 재사용 탐지, 토큰 회전 생략
			// 로그아웃했거나 이미 쓴 Refresh Token으로도 Access Token 계속 발급
			if (token.isExpired()) {
				throw new BusinessException(ErrorCode.UNAUTHORIZED, "expired refresh token");
			}
			AppUser user = token.getUser();
			return TokenResponse.of(createAccessToken(user), req.refreshToken(), user);
		}
		// 🟢 SECURE (원본 그대로)
		if (token.isRevoked()) {
			tokens.revokeAllByUserId(token.getUser().getId());
			throw new BusinessException(ErrorCode.UNAUTHORIZED, "refresh token reuse detected");
		}
		if (token.isExpired()) {
			throw new BusinessException(ErrorCode.UNAUTHORIZED, "expired refresh token");
		}

		token.revoke();
		return issueTokens(token.getUser());
		// === [VULN 4-2] END ===
	}

	/**
	 * 로그아웃 < API 4.4 >
	 *
	 * <p>없는 토큰이어도 예외를 던지지 않는다. 로그아웃은 멱등해야 하고,
	 * 실패를 알려주면 토큰 존재 여부를 확인하는 수단이 된다.
	 */
	@Transactional
	public void logout(TokenRequest req) {
		// === [VULN 4-2] guideline:4-2 | owner:P2 | START ===
		if (vulnToggle.on("4-2")) {   // 🔴 INSECURE
			// 서버 쪽 토큰 폐기 생략, 컨트롤러에서 쿠키만 삭제
			// 값을 복사해 둔 쪽은 로그아웃 뒤에도 재발급 가능
			return;
		}
		// 🟢 SECURE (원본 그대로)
		tokens.findByTokenHash(sha256(req.refreshToken()))
				.ifPresent(RefreshToken::revoke);
		// === [VULN 4-2] END ===
	}

	/** 로그아웃한 사용자의 Access Token을 끊는다. Refresh 쿠키가 없어도 동작하게 토큰의 사용자로 찾는다 */
	@Transactional
	public void endAccessTokens(String publicId) {
		// === [VULN 4-2] guideline:4-2 | owner:P2 | START ===
		// 🔴 INSECURE(토글 on): 끊지 않아 로그아웃 뒤에도 Access Token이 만료까지 통한다
		if (!vulnToggle.on("4-2")) {   // 🟢 SECURE
			users.bumpTokenVersion(publicId);
		}
		// === [VULN 4-2] END ===
	}

}
