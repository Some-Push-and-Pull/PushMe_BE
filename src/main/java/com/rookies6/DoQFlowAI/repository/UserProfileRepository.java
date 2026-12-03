// 소유: P1 본영
package com.rookies6.DoQFlowAI.repository;

import com.rookies6.DoQFlowAI.entity.UserProfile;
import org.springframework.data.jpa.repository.JpaRepository;

/** 내 프로필 < API 28~31 > — 키는 user_id */
public interface UserProfileRepository extends JpaRepository<UserProfile, Long> {
}
