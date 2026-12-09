// 소유: P2 승혁
package com.rookies6.DoQFlowAI.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 조직 구성원 배정 < 명세 v2.19 4.3 >. 같은 조직에 같은 사람은 한 번만 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "org_member")
public class OrgMember extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "unit_id", nullable = false)
	private OrgUnit unit;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private AppUser user;

	@Column(length = 30)
	private String positionTitle;

	@Column(name = "is_leader", nullable = false)
	private boolean leader;

	@Column(nullable = false)
	private int sortOrder;

	@Builder
	private OrgMember(OrgUnit unit, AppUser user, String positionTitle, boolean leader, int sortOrder) {
		this.unit = unit;
		this.user = user;
		this.positionTitle = positionTitle;
		this.leader = leader;
		this.sortOrder = sortOrder;
	}

	/** 직책, 리더 여부, 순서를 한 번에 바꾼다 */
	public void update(String positionTitle, boolean leader, int sortOrder) {
		this.positionTitle = positionTitle;
		this.leader = leader;
		this.sortOrder = sortOrder;
	}
}
