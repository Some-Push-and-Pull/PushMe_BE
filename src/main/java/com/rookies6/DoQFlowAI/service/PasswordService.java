// 소유: P1 본영
package com.rookies6.DoQFlowAI.service;

import com.rookies6.DoQFlowAI.dto.request.PasswordChangeRequest;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.AuditEventType;
import com.rookies6.DoQFlowAI.entity.AuditResult;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.repository.AppUserRepository;
import com.rookies6.DoQFlowAI.repository.RefreshTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 비밀번호 변경과 계정 보안 공통 동작 < API 32 >
 *
 * <p>{@link #revokeAllSessions(Long)}는 탈퇴, 초기화 승인, 사용자 관리(정지)에서도 재사용한다.
 */
@Service
@RequiredArgsConstructor
public class PasswordService {

    private final AppUserRepository users;
    private final RefreshTokenRepository tokens;
    private final PasswordEncoder passwordEncoder;
    private final AuditService audit;

    /**
     * 내 비밀번호 변경 < API 32 >
     * 현재 비밀번호를 확인하고, 바꾼 뒤에는 로그인 토큰(Refresh Token)을 전부 폐기한다.
     * 다른 기기에 남은 로그인도 함께 끊긴다. 이미 발급된 Access Token은 만료(15분)까지 남는다.
     */
    @Transactional
    public void change(Long userId, PasswordChangeRequest req) {
        AppUser user = users.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "user not found: " + userId));

        if (!passwordEncoder.matches(req.currentPassword(), user.getPasswordHash())) {
            audit.log(AuditEventType.PASSWORD_CHANGE, AuditResult.FAILURE,
                    user.getId(), "APP_USER", user.getId(), "current password mismatch");
            throw new BusinessException(ErrorCode.CURRENT_PASSWORD_MISMATCH, "current password mismatch: userId=" + userId);
        }
        if (passwordEncoder.matches(req.newPassword(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "new password equals current: userId=" + userId);
        }

        user.changePassword(passwordEncoder.encode(req.newPassword()));
        revokeAllSessions(user.getId());
        audit.log(AuditEventType.PASSWORD_CHANGE, AuditResult.SUCCESS,
                user.getId(), "APP_USER", user.getId(), "password changed, sessions revoked");
    }

    /** 그 사용자의 로그인 토큰(Refresh Token)을 전부 폐기한다. 다른 기능에서 재사용 */
    @Transactional
    public void revokeAllSessions(Long userId) {
        tokens.revokeAllByUserId(userId);
    }
}