package com.rookies6.DoQFlowAI.dto.response;

import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.DocumentPermission;
import com.rookies6.DoQFlowAI.entity.PermissionStatus;
import com.rookies6.DoQFlowAI.service.AuditService;
import java.time.LocalDateTime;

/**
 * 열람자 한 명 < API 5.7 >
 *
 * <p>이메일은 마스킹한다 (3-3). 이 응답은 그 문서의 등록자에게만 나가지만, 다른 사람의 로그인 ID이기 때문이다.
 * 화면은 이미 초대한 사람인지를 이메일이 아니라 uuid로 확인한다.
 *
 * <p>내부 PK(AppUser.id)는 내보내지 않는다. 회수(P-4)도 uuid로 받는다.
 */
public record PermissionResponse(
        Long permissionId,
        String uuid,
        String name,
        String email,
        PermissionStatus status,
        LocalDateTime grantedAt,
        LocalDateTime respondedAt
) {

    public static PermissionResponse of(DocumentPermission permission, boolean exposeEmail) {
        AppUser user = permission.getUser();
        return new PermissionResponse(
                permission.getId(),
                user.getPublicId(),
                user.getName(),
                exposeEmail ? user.getEmail() : AuditService.maskEmail(user.getEmail()),
                permission.getStatus(),
                permission.getGrantedAt(),
                permission.getRespondedAt());
    }
}