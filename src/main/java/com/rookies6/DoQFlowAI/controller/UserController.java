package com.rookies6.DoQFlowAI.controller;

import com.rookies6.DoQFlowAI.dto.request.UserLookupRequest;
import com.rookies6.DoQFlowAI.dto.response.ApiResponse;
import com.rookies6.DoQFlowAI.dto.response.MeDebugResponse;
import com.rookies6.DoQFlowAI.dto.response.MeResponse;
import com.rookies6.DoQFlowAI.dto.response.UserLookupResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.exception.UserNotFoundException;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.AppUserRepository;
import com.rookies6.DoQFlowAI.security.AccessPolicy;
import com.rookies6.DoQFlowAI.security.CurrentUser;
import com.rookies6.DoQFlowAI.security.RateLimiter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 사용자 API < API 4.5, 5.1 > */
@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController {

    private final AccessPolicy accessPolicy;
    private final AppUserRepository users;
    private final RateLimiter rateLimiter;
    private final VulnToggle vulnToggle;

    /**
     * 내 정보 < API 4.5 >
     * CurrentUserResolver가 이미 DB에서 읽어 주입하므로 다시 조회하지 않는다.
     */
    @GetMapping("/me")
    public ApiResponse<?> me(@CurrentUser AppUser me) {
        // === [VULN 5-2] guideline:5-2 | owner:P2 | START ===
        if (vulnToggle.on("5-2")) {   // 🔴 INSECURE
            // 엔티티 내부 필드 그대로 노출, passwordHash·내부 id·실패 횟수·잠금 시각 포함
            return ApiResponse.ok(MeDebugResponse.of(me));
        }
        // 🟢 SECURE (원본 그대로)
        return ApiResponse.ok(MeResponse.of(me));
        // === [VULN 5-2] END ===
    }

    /**
     * 이메일로 사용자 조회 < API 5.1 >
     *
     * <p>정확한 이메일 하나만 받는다. 부분 검색·전체 명부 조회가 아니다.
     * 직급 판정은 AccessPolicy.registerOrThrow를 재사용한다 —
     * "문서를 등록할 수 있는 사람 = 초대할 수 있는 사람"이라 판정이 같고,
     * 따로 만들면 두 곳이 어긋날 수 있다 (SEC-02).
     *
     * <p>이메일이 주소와 접근 로그에 남지 않게 본문으로 받는다 (5-2).
     */
    @PostMapping("/lookup")
    public ApiResponse<?> lookup(@CurrentUser AppUser me, @Valid @RequestBody UserLookupRequest request) {
        return findByEmail(me, request.email());
    }

    // === [VULN 5-2] guideline:5-2 | owner:P2 | START ===
    /** 🔴 INSECURE: 이메일이 주소에 남는 예전 방식. 5-2 ON에서만 열리고 OFF면 없는 경로처럼 404 */
    @GetMapping("/lookup")
    public ApiResponse<?> lookupByQuery(@CurrentUser AppUser me, @RequestParam @NotBlank String email) {
        if (!vulnToggle.on("5-2")) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        return findByEmail(me, email);
    }
    // === [VULN 5-2] END ===

    private ApiResponse<?> findByEmail(AppUser me, String email) {
        // === [VULN 3-3] guideline:3-3 | owner:P2 | START ===
        if (vulnToggle.on("3-3")) {   // 🔴 INSECURE
            // 권한·횟수 제한 생략, 이메일 부분 검색으로 전체 목록(uuid·이름·이메일) 노출
            List<UserLookupResponse> matches = users.findByEmailContainingOrderByEmailAsc(email)
                    .stream().map(UserLookupResponse::of).toList();
            return ApiResponse.ok(matches);
        }
        // 🟢 SECURE (원본 그대로 + @Email 이동)
        // @Email을 런타임에 끌 수 없어 어노테이션을 떼고 여기서 직접 검사한다.
        // registerOrThrow보다 먼저 검사해야 형식 오류(400)가 권한 거부(403)보다 우선된다.
        if (!email.matches("^[^@\\s]+@[^@\\s]+$")) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "invalid email format");
        }
        // 분당 30회 (API 5.1). 이메일을 하나씩 넣어 보며 가입 여부를 알아내는 것을 늦춘다
        rateLimiter.checkLookup(me.getId());
        accessPolicy.registerOrThrow(me.getId());

        AppUser target = users.findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException("email lookup miss"));

        return ApiResponse.ok(UserLookupResponse.of(target));
        // === [VULN 3-3] END ===
    }
}
