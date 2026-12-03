// 소유: P1 본영
package com.rookies6.DoQFlowAI.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.rookies6.DoQFlowAI.dto.request.ProfileUpdateRequest;
import com.rookies6.DoQFlowAI.dto.response.ProfileResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.UserProfile;
import com.rookies6.DoQFlowAI.entity.UserRole;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.AppUserRepository;
import com.rookies6.DoQFlowAI.repository.UserProfileRepository;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

/** 내 프로필 단위 테스트 < API 28~31 > — 토글 OFF 기준, 이미지는 임시 폴더 */
class ProfileServiceTest {

	private static final byte[] PNG_BYTES = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3};

	@TempDir
	Path uploadDir;

	private ProfileService service;
	private AppUser staff;
	private final Map<Long, UserProfile> store = new HashMap<>();

	@BeforeEach
	void setUp() {
		AppUserRepository users = mock(AppUserRepository.class);
		UserProfileRepository profiles = mock(UserProfileRepository.class);
		when(profiles.findById(any())).thenAnswer(inv -> Optional.ofNullable(store.get(inv.<Long>getArgument(0))));
		when(profiles.save(any())).thenAnswer(inv -> {
			UserProfile p = inv.getArgument(0);
			store.put(p.getUserId(), p);
			return p;
		});
		service = new ProfileService(users, profiles, new ProfileImageStorage(uploadDir.toString()),
				mock(AuditService.class), mock(VulnToggle.class));

		staff = AppUser.builder().email("staff@example.com").passwordHash("x").name("사원").rankLevel(1).build();
		ReflectionTestUtils.setField(staff, "id", 1L);
		when(users.findById(1L)).thenReturn(Optional.of(staff));
	}

	@Test
	void emptyProfileHasNoImage() {
		ProfileResponse p = service.get(staff);
		assertThat(p.email()).isEqualTo("staff@example.com");
		assertThat(p.phone()).isNull();
		assertThat(p.hasImage()).isFalse();
	}

	@Test
	void updateIgnoresRankLevelAndRole() {
		ProfileResponse p = service.update(staff, new ProfileUpdateRequest("010-1234-5678", "안녕하세요", 2, "ADMIN"));

		assertThat(p.phone()).isEqualTo("010-1234-5678");
		assertThat(p.bio()).isEqualTo("안녕하세요");
		assertThat(staff.getRankLevel()).isEqualTo(1);
		assertThat(staff.getRole()).isEqualTo(UserRole.USER);
	}

	@Test
	void nullKeepsAndBlankClears() {
		service.update(staff, new ProfileUpdateRequest("010-1111-2222", "소개", null, null));
		ProfileResponse p = service.update(staff, new ProfileUpdateRequest(null, "", null, null));
		assertThat(p.phone()).isEqualTo("010-1111-2222");
		assertThat(p.bio()).isNull();
	}

	@Test
	void pngIsStoredAndServedWithServerContentType() {
		MockMultipartFile file = new MockMultipartFile("file", "me.svg", "image/svg+xml", PNG_BYTES);
		ProfileResponse p = service.uploadImage(staff, file);

		assertThat(p.hasImage()).isTrue();
		ProfileService.ProfileImage image = service.image(staff);
		assertThat(image.contentType()).isEqualTo("image/png");   // 브라우저가 보낸 값이 아니라 서버 판정
		assertThat(image.bytes()).isEqualTo(PNG_BYTES);
		assertThat(store.get(1L).getImageFilename()).endsWith(".png").doesNotContain("me");
	}

	@Test
	void svgAndHtmlAreRejected() {
		for (String body : new String[] {"<svg onload=alert(1)>", "<html><script>alert(1)</script>"}) {
			MockMultipartFile file = new MockMultipartFile("file", "x.png", "image/png", body.getBytes(StandardCharsets.UTF_8));
			assertThatThrownBy(() -> service.uploadImage(staff, file))
					.extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.VALIDATION_ERROR);
		}
	}

	@Test
	void over2MbIs413() {
		byte[] big = new byte[(int) ProfileService.MAX_IMAGE_BYTES + 1];
		System.arraycopy(PNG_BYTES, 0, big, 0, PNG_BYTES.length);
		MockMultipartFile file = new MockMultipartFile("file", "big.png", "image/png", big);
		assertThatThrownBy(() -> service.uploadImage(staff, file))
				.extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.FILE_TOO_LARGE);
	}

	@Test
	void noImageIs404() {
		assertThatThrownBy(() -> service.image(staff))
				.extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
	}
}
