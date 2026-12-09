// 소유: P2 승혁
package com.rookies6.DoQFlowAI.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.rookies6.DoQFlowAI.dto.request.OrgUnitCreateRequest;
import com.rookies6.DoQFlowAI.dto.request.OrgUnitUpdateRequest;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.OrgUnit;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.repository.OrgMemberRepository;
import com.rookies6.DoQFlowAI.repository.OrgUnitRepository;
import java.util.Optional;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/** 조직도 편집 < 명세 v2.19 4.4 > — 관리자만, 팀장과 사원은 403 */
class OrgEditServiceTest {

	private OrgUnitRepository units;
	private OrgMemberRepository members;
	private OrgEditService service;
	private AppUser admin;
	private AppUser leader;
	private AppUser staff;
	private OrgUnit root;
	private OrgUnit team;

	@BeforeEach
	void setUp() {
		units = mock(OrgUnitRepository.class);
		members = mock(OrgMemberRepository.class);
		service = new OrgEditService(units, members, new AdminGuard());
		admin = user(1L, 3);
		leader = user(2L, 2);
		staff = user(3L, 1);
		root = unit(10L, null, "본부");
		team = unit(11L, root, "개발팀");
		when(units.findById(10L)).thenReturn(Optional.of(root));
		when(units.findById(11L)).thenReturn(Optional.of(team));
		when(units.findById(99L)).thenReturn(Optional.empty());
		when(units.save(any(OrgUnit.class))).thenAnswer(inv -> {
			OrgUnit u = inv.getArgument(0);
			ReflectionTestUtils.setField(u, "id", 12L);
			return u;
		});
	}

	private static AppUser user(long id, int rankLevel) {
		AppUser u = AppUser.builder().email("u" + id + "@example.com").passwordHash("FAKE-LAB-HASH")
				.name("u" + id).rankLevel(rankLevel).build();
		ReflectionTestUtils.setField(u, "id", id);
		ReflectionTestUtils.setField(u, "publicId", "uuid-" + id);
		return u;
	}

	private static OrgUnit unit(long id, OrgUnit parent, String name) {
		OrgUnit u = OrgUnit.builder().parent(parent).name(name).sortOrder(0).build();
		ReflectionTestUtils.setField(u, "id", id);
		return u;
	}

	private static void assertError(ThrowingCallable call, ErrorCode code) {
		assertThatThrownBy(call).isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(code);
	}

	@Test
	void nonAdmin_403_beforeLookup() {
		for (AppUser actor : new AppUser[] {leader, staff}) {
			assertError(() -> service.createUnit(actor, new OrgUnitCreateRequest("팀", null, 0)), ErrorCode.FORBIDDEN);
			assertError(() -> service.updateUnit(actor, 99L, new OrgUnitUpdateRequest("팀", null, 0)), ErrorCode.FORBIDDEN);
			assertError(() -> service.deleteUnit(actor, 99L), ErrorCode.FORBIDDEN);
		}
		verify(units, never()).save(any());
	}

	@Test
	void createUnit_underParent() {
		assertThat(service.createUnit(admin, new OrgUnitCreateRequest(" 기획팀 ", 10L, null))).containsEntry("unitId", 12L);
		verify(units).save(any(OrgUnit.class));
	}

	@Test
	void createUnit_missingParent_404() {
		assertError(() -> service.createUnit(admin, new OrgUnitCreateRequest("팀", 99L, 0)), ErrorCode.NOT_FOUND);
	}

	@Test
	void updateUnit_changesNameParentOrder() {
		service.updateUnit(admin, 11L, new OrgUnitUpdateRequest("플랫폼팀", null, 3));

		assertThat(team.getName()).isEqualTo("플랫폼팀");
		assertThat(team.getParentId()).isNull();
		assertThat(team.getSortOrder()).isEqualTo(3);
	}

	@Test
	void updateUnit_selfOrDescendantAsParent_400() {
		assertError(() -> service.updateUnit(admin, 10L, new OrgUnitUpdateRequest("본부", 10L, 0)), ErrorCode.VALIDATION_ERROR);
		assertError(() -> service.updateUnit(admin, 10L, new OrgUnitUpdateRequest("본부", 11L, 0)), ErrorCode.VALIDATION_ERROR);
	}

	@Test
	void deleteUnit_notEmpty_400_emptyDeleted() {
		when(units.existsByParentId(10L)).thenReturn(true);
		assertError(() -> service.deleteUnit(admin, 10L), ErrorCode.VALIDATION_ERROR);

		when(members.existsByUnitId(11L)).thenReturn(true);
		assertError(() -> service.deleteUnit(admin, 11L), ErrorCode.VALIDATION_ERROR);

		when(members.existsByUnitId(11L)).thenReturn(false);
		service.deleteUnit(admin, 11L);
		verify(units).delete(team);
	}
}
