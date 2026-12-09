// 소유: P2 승혁
package com.rookies6.DoQFlowAI.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.rookies6.DoQFlowAI.dto.response.OrgChartResponse;
import com.rookies6.DoQFlowAI.dto.response.OrgPersonResponse;
import com.rookies6.DoQFlowAI.dto.response.OrgUnitNodeResponse;
import com.rookies6.DoQFlowAI.dto.response.UserCardResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.OrgMember;
import com.rookies6.DoQFlowAI.entity.OrgUnit;
import com.rookies6.DoQFlowAI.entity.UserProfile;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.repository.AppUserRepository;
import com.rookies6.DoQFlowAI.repository.OrgMemberRepository;
import com.rookies6.DoQFlowAI.repository.OrgUnitRepository;
import com.rookies6.DoQFlowAI.repository.UserProfileRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/** 조직도 조회, 미니 카드, 이미지 < 명세 v2.19 4.4, 4.5 > — 관리자, 팀장, 사원 */
class OrgChartServiceTest {

	private OrgUnitRepository units;
	private OrgMemberRepository members;
	private AppUserRepository users;
	private UserProfileRepository profiles;
	private ProfileImageStorage storage;
	private OrgChartService service;

	private AppUser admin;
	private AppUser leader;
	private AppUser staff;
	private AppUser suspended;
	private AppUser unassignedStaff;
	private OrgUnit root;
	private OrgUnit team;
	private UserProfile leaderProfile;

	@BeforeEach
	void setUp() {
		units = mock(OrgUnitRepository.class);
		members = mock(OrgMemberRepository.class);
		users = mock(AppUserRepository.class);
		profiles = mock(UserProfileRepository.class);
		storage = mock(ProfileImageStorage.class);
		service = new OrgChartService(units, members, users, profiles, storage);
		admin = user(1L, "홍서연", 3);
		leader = user(2L, "팀장A", 2);
		staff = user(3L, "사원A", 1);
		suspended = user(4L, "정지됨", 1);
		suspended.suspend();
		unassignedStaff = user(5L, "미배정", 1);

		root = unit(10L, null, "본부", 0);
		team = unit(11L, root, "개발팀", 0);
		List<OrgMember> rows = List.of(
				member(root, admin, "총괄", true),
				member(team, leader, "팀장", true),
				member(team, staff, null, false),
				member(team, suspended, null, false));
		when(units.findAllByOrderBySortOrderAscIdAsc()).thenReturn(List.of(root, team));
		when(members.findAllWithUserAndUnit()).thenReturn(rows);
		when(users.findAll()).thenReturn(List.of(admin, leader, staff, suspended, unassignedStaff));
		leaderProfile = UserProfile.empty(2L);
		leaderProfile.changeImage("a.png", "image/png");
		leaderProfile.changeBio("백엔드 팀장");
		when(profiles.findAll()).thenReturn(List.of(leaderProfile));
	}

	private static AppUser user(long id, String name, int rankLevel) {
		AppUser u = AppUser.builder().email("u" + id + "@example.com").passwordHash("FAKE-LAB-HASH")
				.name(name).rankLevel(rankLevel).build();
		ReflectionTestUtils.setField(u, "id", id);
		ReflectionTestUtils.setField(u, "publicId", "uuid-" + id);
		return u;
	}

	private static OrgUnit unit(long id, OrgUnit parent, String name, int sortOrder) {
		OrgUnit u = OrgUnit.builder().parent(parent).name(name).sortOrder(sortOrder).build();
		ReflectionTestUtils.setField(u, "id", id);
		return u;
	}

	private static OrgMember member(OrgUnit unit, AppUser user, String title, boolean leader) {
		return OrgMember.builder().unit(unit).user(user).positionTitle(title).leader(leader).sortOrder(0).build();
	}

	@Test
	void tree_nestsUnitsAndSkipsInactive() {
		OrgChartResponse chart = service.chart(staff);

		assertThat(chart.units()).hasSize(1);
		OrgUnitNodeResponse top = chart.units().get(0);
		assertThat(top.name()).isEqualTo("본부");
		assertThat(top.members()).extracting(OrgPersonResponse::name).containsExactly("홍서연");
		OrgUnitNodeResponse dev = top.children().get(0);
		assertThat(dev.name()).isEqualTo("개발팀");
		assertThat(dev.members()).extracting(OrgPersonResponse::name).containsExactly("팀장A", "사원A");
	}

	@Test
	void person_hasNoEmail_andCanMessageRule() {
		OrgChartResponse chart = service.chart(staff);
		OrgPersonResponse adminItem = chart.units().get(0).members().get(0);
		OrgPersonResponse leaderItem = chart.units().get(0).children().get(0).members().get(0);
		OrgPersonResponse self = chart.units().get(0).children().get(0).members().get(1);

		assertThat(adminItem.canMessage()).isFalse();
		assertThat(leaderItem.canMessage()).isTrue();
		assertThat(leaderItem.hasImage()).isTrue();
		assertThat(leaderItem.uuid()).isEqualTo("uuid-2");
		assertThat(self.canMessage()).isFalse();
		assertThat(OrgPersonResponse.class.getRecordComponents())
				.extracting(c -> c.getName())
				.containsExactly("uuid", "name", "rankLevel", "positionTitle", "leader", "hasImage", "canMessage");
	}

	@Test
	void unassigned_onlyForAdmin() {
		assertThat(service.chart(staff).unassigned()).isNull();
		assertThat(service.chart(leader).unassigned()).isNull();
		assertThat(service.chart(admin).unassigned()).extracting(OrgPersonResponse::name).containsExactly("미배정");
	}

	private static void assertNotFound(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
		assertThatThrownBy(call).isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
	}

	@Test
	void card_showsFirstUnitAndBio_withoutEmail() {
		when(users.findByPublicId("uuid-2")).thenReturn(Optional.of(leader));
		when(members.findAllByUserIdWithUnit(2L)).thenReturn(List.of(member(team, leader, "팀장", true)));
		when(profiles.findById(2L)).thenReturn(Optional.of(leaderProfile));

		UserCardResponse card = service.card("uuid-2");

		assertThat(card.name()).isEqualTo("팀장A");
		assertThat(card.rankLevel()).isEqualTo(2);
		assertThat(card.unitName()).isEqualTo("개발팀");
		assertThat(card.positionTitle()).isEqualTo("팀장");
		assertThat(card.bio()).isEqualTo("백엔드 팀장");
		assertThat(UserCardResponse.class.getRecordComponents())
				.extracting(c -> c.getName())
				.containsExactly("name", "rankLevel", "unitName", "positionTitle", "bio");
	}

	@Test
	void card_unassignedHasNullUnit() {
		when(users.findByPublicId("uuid-5")).thenReturn(Optional.of(unassignedStaff));
		when(members.findAllByUserIdWithUnit(5L)).thenReturn(List.of());
		when(profiles.findById(5L)).thenReturn(Optional.empty());

		UserCardResponse card = service.card("uuid-5");

		assertThat(card.unitName()).isNull();
		assertThat(card.positionTitle()).isNull();
	}

	@Test
	void card_missingOrInactive_same404() {
		when(users.findByPublicId("nope")).thenReturn(Optional.empty());
		when(users.findByPublicId("uuid-4")).thenReturn(Optional.of(suspended));

		assertNotFound(() -> service.card("nope"));
		assertNotFound(() -> service.card("uuid-4"));
	}

	@Test
	void image_noImageOrInactive_404() {
		when(users.findByPublicId("uuid-3")).thenReturn(Optional.of(staff));
		when(profiles.findById(3L)).thenReturn(Optional.empty());
		when(users.findByPublicId("uuid-4")).thenReturn(Optional.of(suspended));

		assertNotFound(() -> service.image("uuid-3"));
		assertNotFound(() -> service.image("uuid-4"));
	}

	@Test
	void image_returnsStoredBytesAndType() {
		UserProfile p = leaderProfile;
		when(users.findByPublicId("uuid-2")).thenReturn(Optional.of(leader));
		when(profiles.findById(2L)).thenReturn(Optional.of(p));
		when(storage.exists("a.png")).thenReturn(true);
		when(storage.read("a.png")).thenReturn(new byte[] {1, 2});

		assertThat(service.image("uuid-2").contentType()).isEqualTo("image/png");
		assertThat(service.image("uuid-2").bytes()).containsExactly(1, 2);
	}
}
