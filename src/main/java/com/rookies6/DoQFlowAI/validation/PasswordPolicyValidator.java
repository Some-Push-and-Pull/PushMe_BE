package com.rookies6.DoQFlowAI.validation;

import com.rookies6.DoQFlowAI.lab.VulnToggle;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.regex.Pattern;

/**
 * [VULN 3-1] 비밀번호 정책 검사.
 * 안전: 8~64자 + 영문·숫자·특수문자 중 2종 이상.
 * 취약(토글 on): 최소 길이·조합 검사 생략(1234/aaaa/이메일 허용). 단 최대 64자는 유지(BCrypt 72바이트 한계).
 */
public class PasswordPolicyValidator implements ConstraintValidator<PasswordPolicy, String> {

	private static final int MIN = 8;
	private static final int MAX = 64;
	private static final Pattern COMBO = Pattern.compile(
			"^(?=.*[A-Za-z])(?=.*\\d).*$|^(?=.*[A-Za-z])(?=.*[^A-Za-z\\d]).*$|^(?=.*\\d)(?=.*[^A-Za-z\\d]).*$");

	private final VulnToggle vulnToggle;

	public PasswordPolicyValidator(VulnToggle vulnToggle) {
		this.vulnToggle = vulnToggle;
	}

	@Override
	public boolean isValid(String password, ConstraintValidatorContext context) {
		if (password == null) {
			return true; // null/빈값은 @NotBlank가 따로 잡는다
		}
		// 최대 길이는 양쪽 공통 (BCrypt 72바이트 초과 방지)
		if (password.length() > MAX) {
			return false;
		}
		// === [VULN 3-1] guideline:3-1 | owner:P1 | START ===
		if (vulnToggle.on("3-1")) {   // 🔴 INSECURE: 최소 길이·조합 검사 생략
			return true;
		}
		// === [VULN 3-1] END ===
		// 🟢 SECURE: 8~64자 + 2종 이상 조합
		return password.length() >= MIN && COMBO.matcher(password).matches();
	}
}