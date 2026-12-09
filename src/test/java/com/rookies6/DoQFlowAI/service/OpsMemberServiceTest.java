// === [FEAT members] owner:P3 | START ===
package com.rookies6.DoQFlowAI.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.rookies6.DoQFlowAI.dto.response.OpsMemberDebugResponse;
import com.rookies6.DoQFlowAI.dto.response.OpsMemberResponse;
import com.rookies6.DoQFlowAI.dto.response.PageResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.UserProfile;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.OpsMemberRepository;
import com.rookies6.DoQFlowAI.repository.UserProfileRepository;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.test.util.ReflectionTestUtils;

/** 운영 관리 > 사원 조회 (PUSHME.md 2차 확장 6-3) */
class OpsMemberServiceTest {

	private OpsMemberRepository members;
	private UserProfileRepository profiles;
	private VulnToggle vulnToggle;
	private OpsMemberService service;
	private AppUser staff;
	private AppUser leader;
	private AppUser admin;

	@BeforeEach
	void setUp() {
		members = mock(OpsMemberRepository.class);
		profiles = mock(UserProfileRepository.class);
		vulnToggle = mock(VulnToggle.class);
		service = new OpsMemberService(members, profiles, vulnToggle);
		staff = user(1L, "abcd@pushme.md", 1);
		leader = user(2L, "lead@pushme.md", 2);
		admin = user(9L, "hongseoyeon@pushme.md", 3);

		UserProfile profile = mock(UserProfile.class);
		when(profile.getUserId()).thenReturn(1L);
		when(profile.getPhone()).thenReturn("010-1234-5678");
		when(profiles.findAllById(anyIterable())).thenReturn(List.of(profile));
		when(members.search(any(), any())).thenReturn(new PageImpl<>(List.of(staff)));
	}

	private static AppUser user(long id, String email, int rankLevel) {
		AppUser u = AppUser.builder().email(email).passwordHash("FAKE-LAB-HASH").name("이름" + id)
				.rankLevel(rankLevel).build();
		ReflectionTestUtils.setField(u, "id", id);
		return u;
	}

	@Test
	void staffIsForbidden() {
		assertThatThrownBy(() -> service.list(staff, null, 0, 20))
				.isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).getErrorCode())
				.isEqualTo(ErrorCode.FORBIDDEN);
		verify(members, never()).search(any(), any());
	}

	@Test
	void leaderAndAdminCanList_withMaskedEmailAndPhone() {
		for (AppUser me : new AppUser[] {leader, admin}) {
			PageResponse<?> res = service.list(me, "  이름 ", 0, 20);
			OpsMemberResponse row = (OpsMemberResponse) res.content().get(0);
			assertThat(row.maskedEmail()).isEqualTo("ab***@pushme.md");
			assertThat(row.maskedPhone()).isEqualTo("010-****-5678");
			assertThat(row.rankLevel()).isEqualTo(1);
		}
		verify(members, org.mockito.Mockito.times(2)).search(eq("이름"), any());
	}

	@Test
	void blankKeywordPassesNull() {
		service.list(leader, "  ", 0, 20);
		verify(members).search(isNull(), any());
	}

	@Test
	void vuln52On_exposesFullEmailPhoneAndInternalId() {
		when(vulnToggle.on("5-2")).thenReturn(true);

		OpsMemberDebugResponse row = (OpsMemberDebugResponse) service.list(leader, null, 0, 20).content().get(0);

		assertThat(row.email()).isEqualTo("abcd@pushme.md");
		assertThat(row.phone()).isEqualTo("010-1234-5678");
		assertThat(row.userId()).isEqualTo(1L);
		assertThat(row.maskedEmail()).isEqualTo("ab***@pushme.md");
		assertThat(row.maskedPhone()).isEqualTo("010-****-5678");
	}

	@Test
	void memberWithoutPhone_hasNullMaskedPhone() {
		when(members.search(any(), any())).thenReturn(new PageImpl<>(List.of(leader)));
		OpsMemberResponse row = (OpsMemberResponse) service.list(admin, null, 0, 20).content().get(0);
		assertThat(row.maskedPhone()).isNull();
	}
}
// === [FEAT members] END ===
