package com.rookies6.DoQFlowAI.security;

import com.rookies6.DoQFlowAI.lab.VulnToggle;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Access Token 발급과 검증 < API 1 >
 *
 * <p><b>subject는 app_user.public_id(UUID)다.</b> 내부 PK(id)를 넣지 않는다.
 * 내부 PK가 토큰에 들어가면 다른 사용자의 id를 추측할 수 있게 된다.
 *
 * <p><b>직급·역할은 토큰에 넣지 않는다.</b> 인가 판정은 요청마다 DB의 rank_level로 한다.
 * 토큰에 직급을 담으면 직급이 바뀐 뒤에도 기존 토큰이 만료될 때까지 예전 권한으로 통과한다 < R-2 >
 *
 * <p>만료는 15분이다. 값은 application.yaml의 jwt.access-expiration에서 읽는다.
 *
 * <p>Refresh Token은 여기서 만들지 않는다. refresh_token.token_hash가 CHAR(64),
 * 즉 SHA-256 16진수 길이이므로 Refresh Token은 JWT가 아니라 임의 문자열이고
 * 그 해시만 저장한다. DB가 새어도 토큰 자체는 쓸 수 없다. 발급은 AuthService 몫이다.
 */
@Component
public class JwtProvider {

	/** HS256은 최소 32바이트 키를 요구한다. 짧으면 jjwt가 WeakKeyException을 던진다 */
	private static final int MIN_SECRET_BYTES = 32;

	/** 4-2 취약 분기 전용 만료 시간 (30일) */
	private static final long LAB_ACCESS_EXPIRATION_MILLIS = Duration.ofDays(30).toMillis();

	/** 토큰 버전 claim 이름 (4-2) */
	private static final String VERSION_CLAIM = "ver";

	/** 검증한 토큰의 내용. 버전이 없는 예전 토큰이면 version은 null */
	public record AccessToken(String publicId, Integer version) {
	}

	private final SecretKey key;
	private final long accessExpirationMillis;
	private final VulnToggle vulnToggle;

	public JwtProvider(
			@Value("${jwt.secret}") String secret,
			@Value("${jwt.access-expiration}") long accessExpirationMillis,
			VulnToggle vulnToggle) {

		byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
		if (bytes.length < MIN_SECRET_BYTES) {
			// 기동 시점에 막는다. 런타임에 터지면 원인을 찾기 어렵다
			throw new IllegalStateException(
					"JWT_SECRET must be at least " + MIN_SECRET_BYTES
							+ " bytes for HS256 (current: " + bytes.length + ")");
		}
		this.key = Keys.hmacShaKeyFor(bytes);
		this.accessExpirationMillis = accessExpirationMillis;
		this.vulnToggle = vulnToggle;
	}

	/** 토큰 버전 0으로 발급한다. 버전이 오른 적 없는 계정에만 쓴다(통합 테스트) */
	public String createAccessToken(String publicId) {
		return createAccessToken(publicId, 0);
	}

	/**
	 * @param publicId app_user.public_id (UUID)
	 * @param tokenVersion app_user.token_version. DB 값이 오르면 이 토큰은 무효가 된다
	 */
	public String createAccessToken(String publicId, int tokenVersion) {
		Instant now = Instant.now();

		long expirationMillis;
		// === [VULN 4-2] guideline:4-2 | owner:P2 | START ===
		if (vulnToggle.on("4-2")) {   // 🔴 INSECURE
			// 권고(30분)를 크게 넘는 30일 만료 적용
			// 탈취된 Access Token이 한 달 동안 유효함
			expirationMillis = LAB_ACCESS_EXPIRATION_MILLIS;
		} else {                       // 🟢 SECURE (원본, jwt.access-expiration 15분)
			expirationMillis = accessExpirationMillis;
		}
		// === [VULN 4-2] END ===

		return Jwts.builder()
				.subject(publicId)
				.claim(VERSION_CLAIM, tokenVersion)
				.issuedAt(Date.from(now))
				.expiration(Date.from(now.plusMillis(expirationMillis)))
				.signWith(key)
				.compact();
	}

	/**
	 * 토큰을 검증하고 subject(publicId)를 돌려준다.
	 *
	 * <p>서명 위변조, 만료, 형식 오류를 모두 io.jsonwebtoken.JwtException 계열로 던진다.
	 * 호출하는 쪽(JwtAuthFilter)에서 한 번에 잡아 401로 처리한다.
	 *
	 * @throws io.jsonwebtoken.JwtException 토큰이 유효하지 않을 때
	 */
	public String parsePublicId(String token) {
		return parse(token).publicId();
	}

	/** parsePublicId와 같은 검증을 하고 토큰 버전까지 돌려준다 */
	public AccessToken parse(String token) {
		Claims claims = Jwts.parser()
				.verifyWith(key)
				.build()
				.parseSignedClaims(token)
				.getPayload();
		return new AccessToken(claims.getSubject(), claims.get(VERSION_CLAIM, Integer.class));
	}
}
