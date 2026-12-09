// 소유: P2 승혁
package com.rookies6.DoQFlowAI.controller;

import com.rookies6.DoQFlowAI.dto.response.ApiResponse;
import com.rookies6.DoQFlowAI.dto.response.OrgChartResponse;
import com.rookies6.DoQFlowAI.dto.response.UserCardResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.security.CurrentUser;
import com.rookies6.DoQFlowAI.service.OrgChartService;
import com.rookies6.DoQFlowAI.service.ProfileService.ProfileImage;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * 조직도 조회, 미니 카드, 프로필 이미지 < 명세 v2.19 4.4 > — 로그인 사용자.
 * 4-3 ON이면 전역 캐시 헤더가 빠지므로 토글과 관계없이 no-store를 컨트롤러에서 직접 붙인다 (명세 4.6)
 */
@RestController
@RequiredArgsConstructor
public class OrgChartController {

	private final OrgChartService orgChartService;

	@GetMapping("/org-chart")
	public ResponseEntity<ApiResponse<OrgChartResponse>> chart(@CurrentUser AppUser me) {
		return ResponseEntity.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(orgChartService.chart(me)));
	}

	@GetMapping("/users/{uuid}/card")
	public ResponseEntity<ApiResponse<UserCardResponse>> card(@PathVariable String uuid) {
		return ResponseEntity.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(orgChartService.card(uuid)));
	}

	/** 저장된 Content-Type 그대로, nosniff와 no-store 직접 지정 */
	@GetMapping("/users/{uuid}/image")
	public ResponseEntity<byte[]> image(@PathVariable String uuid) {
		ProfileImage image = orgChartService.image(uuid);
		return ResponseEntity.ok()
				.contentType(MediaType.parseMediaType(image.contentType()))
				.cacheControl(CacheControl.noStore())
				.header("X-Content-Type-Options", "nosniff")
				.body(image.bytes());
	}
}
