// 소유: P1 본영
package com.rookies6.DoQFlowAI.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 내 프로필 (V5__user_profile.sql) < API 28~31 > — app_user와 1:1, 기본 키가 곧 user_id */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "user_profile")
public class UserProfile {

	@Id
	private Long userId;

	@Column(length = 20)
	private String phone;

	@Column(length = 200)
	private String bio;

	@Column(length = 100)
	private String imageFilename;

	@Column(length = 100)
	private String imageContentType;

	@Column(nullable = false)
	private LocalDateTime updatedAt;

	public static UserProfile empty(Long userId) {
		UserProfile p = new UserProfile();
		p.userId = userId;
		return p;
	}

	public void changePhone(String phone) {
		this.phone = phone;
	}

	public void changeBio(String bio) {
		this.bio = bio;
	}

	public void changeImage(String filename, String contentType) {
		this.imageFilename = filename;
		this.imageContentType = contentType;
	}

	public boolean hasImage() {
		return imageFilename != null;
	}

	@PrePersist
	@PreUpdate
	protected void touch() {
		updatedAt = LocalDateTime.now();
	}
}
