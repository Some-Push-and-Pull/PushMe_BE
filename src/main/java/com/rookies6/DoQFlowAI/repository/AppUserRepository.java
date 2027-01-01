package com.rookies6.DoQFlowAI.repository;

import com.rookies6.DoQFlowAI.entity.AppUser;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * 사용자(app_user) 리포지토리 — 담당 홍서연
 *
 * <p>사용처
 * <ul>
 *   <li>[API A-1] 회원가입 — existsByEmail()</li>
 *   <li>[API A-2] 로그인 — findByEmail()</li>
 *   <li>[API A-3~5] 재발급·로그아웃·내 정보 — findByPublicId()</li>
 *   <li>[API P-1] 초대 대상 검색 — findByEmail()</li>
 *   <li>[AccessPolicy] 등록 권한 판정 — findById()</li>
 * </ul>
 *
 * <p>JWT subject는 publicId(UUID)다. 내부 PK(id)는 응답에 내보내지 않는다.
 */
public interface AppUserRepository extends JpaRepository<AppUser, Long> {

	Optional<AppUser> findByEmail(String email);

	boolean existsByEmail(String email);

	// === [VULN 3-3] guideline:3-3 | owner:P2 | START ===
	// 토글 on 전용. 안전 분기는 findByEmail(정확 일치)만 사용
	List<AppUser> findByEmailContainingOrderByEmailAsc(String keyword);
	// === [VULN 3-3] END ===

	/** 지금 유효한 Access Token 버전. 요청마다 토큰의 버전과 비교한다 (4-2) */
	@Query("select u.tokenVersion from AppUser u where u.publicId = :publicId")
	Optional<Integer> findTokenVersion(@Param("publicId") String publicId);

	/**
	 * 이미 발급된 Access Token을 모두 무효로 만든다 (4-2).
	 * app_user 행을 잠그므로, 별도 트랜잭션인 감사 로그를 남긴 뒤에 부른다.
	 * clearAutomatically를 붙이지 않는다. 붙이면 같은 트랜잭션에서 바꾼 다른 값이 버려진다.
	 */
	@Modifying
	@Query("update AppUser u set u.tokenVersion = u.tokenVersion + 1 where u.publicId = :publicId")
	int bumpTokenVersion(@Param("publicId") String publicId);

	/** JWT subject로 사용자를 찾는다 */
	Optional<AppUser> findByPublicId(String publicId);
}
