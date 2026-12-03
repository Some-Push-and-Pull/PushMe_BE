// 소유: P1 본영
package com.rookies6.DoQFlowAI.service;

import com.rookies6.DoQFlowAI.dto.request.ProfileUpdateRequest;
import com.rookies6.DoQFlowAI.dto.response.ProfileResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.AuditEventType;
import com.rookies6.DoQFlowAI.entity.AuditResult;
import com.rookies6.DoQFlowAI.entity.UserProfile;
import com.rookies6.DoQFlowAI.entity.UserRole;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.AppUserRepository;
import com.rookies6.DoQFlowAI.repository.UserProfileRepository;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * 내 프로필 < API 28~31 > — 모두 본인만. 사용자 ID를 요청으로 받지 않는다.
 * 기존 UserController(/users/me)는 3-3, 5-2 영역이라 고치지 않고 새로 만든다.
 */
@Service
@RequiredArgsConstructor
public class ProfileService {

	static final long MAX_IMAGE_BYTES = 2L * 1024 * 1024;
	private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
	private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};

	private final AppUserRepository users;
	private final UserProfileRepository profiles;
	private final ProfileImageStorage storage;
	private final AuditService audit;
	private final VulnToggle vulnToggle;

	/** 이미지 응답 한 건 (31) */
	public record ProfileImage(byte[] bytes, String contentType) {
	}

	/** < API 28 > 내 프로필 */
	@Transactional(readOnly = true)
	public ProfileResponse get(AppUser me) {
		AppUser user = load(me.getId());
		return ProfileResponse.of(user, profiles.findById(user.getId()).orElse(null));
	}

	/** < API 29 > 연락처와 소개 수정. null이면 그대로, 빈 문자열이면 지운다 */
	@Transactional
	public ProfileResponse update(AppUser me, ProfileUpdateRequest req) {
		AppUser user = load(me.getId());
		UserProfile profile = profileOf(user.getId());
		if (req.phone() != null) {
			profile.changePhone(req.phone().isBlank() ? null : req.phone());
		}
		if (req.bio() != null) {
			profile.changeBio(req.bio().isBlank() ? null : req.bio());
		}
		// === [VULN 4-5] guideline:4-5 | owner:P1 | START ===
		if (vulnToggle.on("4-5")) {   // 🔴 INSECURE: 요청의 rankLevel, role을 그대로 반영해 자기 권한 상승
			if (req.rankLevel() != null) {
				user.changeRankLevel(req.rankLevel());
			}
			if (req.role() != null) {
				user.changeRoleForLab(UserRole.valueOf(req.role().toUpperCase(Locale.ROOT)));
			}
		}
		// 🟢 SECURE(토글 off): rankLevel, role은 읽지 않는다
		// === [VULN 4-5] END ===
		profiles.save(profile);
		audit.log(AuditEventType.PROFILE_UPDATE, AuditResult.SUCCESS, user.getId(), "APP_USER", user.getId(), "profile updated");
		return ProfileResponse.of(user, profile);
	}

	/** < API 30 > 프로필 이미지 올리기. 안전 분기는 PNG, JPG만(파일 앞부분으로 판정), 2MB까지 */
	@Transactional
	public ProfileResponse uploadImage(AppUser me, MultipartFile file) {
		if (file == null || file.isEmpty()) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "empty profile image");
		}
		AppUser user = load(me.getId());
		byte[] bytes = readAll(file);
		String extension;
		String contentType;
		// === [VULN 2-1] guideline:2-1 | owner:P1 | START ===
		if (vulnToggle.on("2-1")) {   // 🔴 INSECURE: 형식 검사 생략, 원래 확장자와 브라우저가 보낸 Content-Type을 그대로 저장
			extension = clientExtension(file.getOriginalFilename());
			contentType = file.getContentType() == null ? "application/octet-stream" : file.getContentType();
		} else {                       // 🟢 SECURE: 크기 2MB, 파일 앞부분(매직 넘버)으로 PNG, JPG만
			if (bytes.length > MAX_IMAGE_BYTES) {
				throw new BusinessException(ErrorCode.FILE_TOO_LARGE, "profile image too large: " + bytes.length);
			}
			if (startsWith(bytes, PNG)) {
				extension = "png";
				contentType = "image/png";
			} else if (startsWith(bytes, JPEG)) {
				extension = "jpg";
				contentType = "image/jpeg";
			} else {
				throw new BusinessException(ErrorCode.VALIDATION_ERROR, "profile image must be png or jpg");
			}
		}
		// === [VULN 2-1] END ===
		UserProfile profile = profileOf(user.getId());
		String old = profile.getImageFilename();
		String stored = storage.store(new ByteArrayInputStream(bytes), extension);
		profile.changeImage(stored, contentType);
		profiles.save(profile);
		storage.deleteQuietly(old);
		audit.log(AuditEventType.PROFILE_UPDATE, AuditResult.SUCCESS, user.getId(), "APP_USER", user.getId(), "profile image changed");
		return ProfileResponse.of(user, profile);
	}

	/** < API 31 > 내 프로필 이미지. 없으면 404 */
	@Transactional(readOnly = true)
	public ProfileImage image(AppUser me) {
		UserProfile profile = profiles.findById(me.getId())
				.filter(UserProfile::hasImage)
				.filter(p -> storage.exists(p.getImageFilename()))
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "no profile image: " + me.getId()));
		return new ProfileImage(storage.read(profile.getImageFilename()), profile.getImageContentType());
	}

	private UserProfile profileOf(Long userId) {
		return profiles.findById(userId).orElseGet(() -> UserProfile.empty(userId));
	}

	private AppUser load(Long userId) {
		return users.findById(userId)
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "user not found: " + userId));
	}

	private static byte[] readAll(MultipartFile file) {
		try (InputStream in = file.getInputStream()) {
			return in.readAllBytes();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static boolean startsWith(byte[] bytes, byte[] magic) {
		return bytes.length >= magic.length && Arrays.equals(Arrays.copyOf(bytes, magic.length), magic);
	}

	/** 취약 분기 전용. 확장자만 영문과 숫자로 남긴다(저장 이름은 여전히 서버가 정한 UUID) */
	private static String clientExtension(String originalName) {
		if (originalName == null || !originalName.contains(".")) {
			return "bin";
		}
		String ext = originalName.substring(originalName.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT)
				.replaceAll("[^a-z0-9]", "");
		return ext.isEmpty() ? "bin" : ext.substring(0, Math.min(ext.length(), 10));
	}
}
