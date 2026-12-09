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
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 조직도의 조직 < 명세 v2.19 4.3 >. 상위 조직이 없으면 최상위 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "org_unit")
public class OrgUnit extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "parent_id")
	private OrgUnit parent;

	@Column(nullable = false, length = 50)
	private String name;

	@Column(nullable = false)
	private int sortOrder;

	@Column(nullable = false)
	private LocalDateTime updatedAt;

	@Builder
	private OrgUnit(OrgUnit parent, String name, int sortOrder) {
		this.parent = parent;
		this.name = name;
		this.sortOrder = sortOrder;
	}

	/** 이름, 상위 조직, 순서를 한 번에 바꾼다. 상위가 null이면 최상위 */
	public void update(String name, OrgUnit parent, int sortOrder) {
		this.name = name;
		this.parent = parent;
		this.sortOrder = sortOrder;
	}

	public Long getParentId() {
		return parent == null ? null : parent.getId();
	}

	@Override
	@PrePersist
	protected void onCreate() {
		super.onCreate();
		updatedAt = getCreatedAt();
	}

	@PreUpdate
	protected void onUpdate() {
		updatedAt = LocalDateTime.now();
	}
}
