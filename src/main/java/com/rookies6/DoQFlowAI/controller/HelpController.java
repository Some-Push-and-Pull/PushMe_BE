package com.rookies6.DoQFlowAI.controller;

import com.rookies6.DoQFlowAI.dto.response.ApiResponse;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 사용자 입력을 파일 경로로 결합하지 않고 정해진 안내만 반환한다. 인증 필요. */
@RestController
public class HelpController {
	private static final Map<String, HelpPage> PAGES = Map.of(
			"guide", new HelpPage("사용 안내", "팀장은 문서를 만들고 버전을 추가하며 열람자를 초대합니다. 사원은 초대를 수락한 문서를 열람합니다."),
			"terms", new HelpPage("실습 이용 안내", "이 환경은 팀의 로컬 개발·진단 실습용입니다. 실제 회사 자료나 타인의 개인정보를 올리지 마세요."),
			"privacy", new HelpPage("실습 데이터 안내", "실습에는 가상 계정과 샘플 문서를 사용합니다. 이 안내는 운영 서비스의 법적 개인정보 처리방침을 대신하지 않습니다."));

	// === [VULN 1-4] guideline:1-4 | owner:LEAD | START ===
	private final VulnToggle vulnToggle;
	private final Path uploadDir;

	public HelpController(VulnToggle vulnToggle, @Value("${app.upload-dir}") String uploadDir) {
		this.vulnToggle = vulnToggle;
		this.uploadDir = Path.of(uploadDir);
	}
	// === [VULN 1-4] END ===

	@GetMapping("/help")
	public ApiResponse<HelpPage> get(@RequestParam(defaultValue = "guide") String page) {
		HelpPage result = PAGES.get(page);
		// === [VULN 1-4] guideline:1-4 | owner:LEAD | START ===
		if (result == null && vulnToggle.on("1-4")) {   // 🔴 INSECURE
			// 미등록 키를 업로드 디렉터리 기준 파일 경로로 그대로 읽는다 (Local File Inclusion)
			// → ?page=../../etc/passwd, ?page=7/1/<storedFilename> (남의 업로드 원본)
			try {
				return ApiResponse.ok(new HelpPage(page, new String(Files.readAllBytes(uploadDir.resolve(page)), StandardCharsets.UTF_8)));
			} catch (IOException | InvalidPathException e) {
				throw new BusinessException(ErrorCode.NOT_FOUND);
			}
		}
		// 🟢 SECURE (원본 그대로): 고정 키 외에는 404
		// === [VULN 1-4] END ===
		if (result == null) throw new BusinessException(ErrorCode.NOT_FOUND);
		return ApiResponse.ok(result);
	}

	public record HelpPage(String title, String content) { }
}
