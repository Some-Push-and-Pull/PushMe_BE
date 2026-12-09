// 소유: P1 본영
package com.rookies6.DoQFlowAI.controller;

import com.rookies6.DoQFlowAI.dto.request.ProfileUpdateRequest;
import com.rookies6.DoQFlowAI.dto.response.ApiResponse;
import com.rookies6.DoQFlowAI.dto.response.ProfileResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.security.CurrentUser;
import com.rookies6.DoQFlowAI.service.ProfileService;
import com.rookies6.DoQFlowAI.service.ProfileService.ProfileImage;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** 내 프로필 API < API 28~31 > — 모두 본인만, 사용자 ID를 받지 않는다 */
@RestController
@RequestMapping("/profile/me")
@RequiredArgsConstructor
public class ProfileController {

	private final ProfileService profileService;

	/** < API 28 > 내 프로필 */
	@GetMapping
	public ApiResponse<ProfileResponse> get(@CurrentUser AppUser me) {
		return ApiResponse.ok(profileService.get(me));
	}

	/** < API 29 > 연락처와 소개 수정 (rankLevel, role, email이 와도 무시) */
	@PatchMapping
	public ApiResponse<ProfileResponse> update(@CurrentUser AppUser me, @Valid @RequestBody ProfileUpdateRequest request) {
		return ApiResponse.ok(profileService.update(me, request), "프로필을 저장했어요.");
	}

	/** < API 30 > 프로필 이미지 올리기 — multipart 필드 file, 201 */
	@PostMapping(path = "/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<ProfileResponse> uploadImage(@CurrentUser AppUser me, @RequestParam("file") MultipartFile file) {
		return ApiResponse.ok(profileService.uploadImage(me, file), "프로필 이미지를 바꿨어요.");
	}

	/** < API 31 > 프로필 이미지 — 저장된 Content-Type 그대로(형식이 깨졌으면 octet-stream), nosniff */
	@GetMapping("/image")
	public ResponseEntity<byte[]> image(@CurrentUser AppUser me) {
		ProfileImage image = profileService.image(me);
		return ResponseEntity.ok()
				.contentType(StoredMediaType.of(image.contentType()))
				.cacheControl(CacheControl.noStore())
				.header("X-Content-Type-Options", "nosniff")
				.body(image.bytes());
	}
}
