// 소유: P2
package com.rookies6.DoQFlowAI.service;

import com.rookies6.DoQFlowAI.dto.request.DocumentCommentCreateRequest;
import com.rookies6.DoQFlowAI.dto.request.DocumentCommentUpdateRequest;
import com.rookies6.DoQFlowAI.dto.response.DocumentCommentResponse;
import com.rookies6.DoQFlowAI.dto.response.DocumentCommentResponse.MentionedUser;
import com.rookies6.DoQFlowAI.dto.response.MentionCandidateResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.AuditEventType;
import com.rookies6.DoQFlowAI.entity.AuditResult;
import com.rookies6.DoQFlowAI.entity.CommentMention;
import com.rookies6.DoQFlowAI.entity.Document;
import com.rookies6.DoQFlowAI.entity.DocumentComment;
import com.rookies6.DoQFlowAI.entity.DocumentPermission;
import com.rookies6.DoQFlowAI.entity.PermissionStatus;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.DocumentNotFoundException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.CommentMentionRepository;
import com.rookies6.DoQFlowAI.repository.DocumentCommentRepository;
import com.rookies6.DoQFlowAI.repository.DocumentPermissionRepository;
import com.rookies6.DoQFlowAI.repository.DocumentRepository;
import com.rookies6.DoQFlowAI.security.AccessPolicy;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 문서 댓글과 멘션 < API 53~56 >. 그 문서를 볼 수 있는 사람만 쓰고, 권한 밖은 404 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DocumentCommentService {

	private static final int MAX_MENTIONS = 10;
	private static final int MAX_CANDIDATES = 10;
	private static final int MAX_QUERY_LENGTH = 20;

	private final DocumentCommentRepository comments;
	private final CommentMentionRepository mentions;
	private final DocumentRepository documents;
	private final DocumentPermissionRepository permissions;
	private final AccessPolicy accessPolicy;
	private final AuditService auditService;
	private final VulnToggle vulnToggle;

	public List<DocumentCommentResponse> list(AppUser me, Long documentId) {
		documentForCommentList(me, documentId);
		List<DocumentComment> found = comments.findByDocumentIdOrderByCreatedAtAscIdAsc(documentId);
		Map<Long, List<MentionedUser>> mentionMap = mentionsOf(found);
		return found.stream()
				.map(c -> DocumentCommentResponse.from(c, me.getId(), mentionMap.getOrDefault(c.getId(), List.of())))
				.toList();
	}

	@Transactional
	public DocumentCommentResponse create(AppUser me, Long documentId, DocumentCommentCreateRequest request) {
		Document document = accessPolicy.readOrNotFound(me.getId(), documentId);

		List<String> uuids = request.mentionUuids() == null
				? List.of()
				: request.mentionUuids().stream().filter(Objects::nonNull).distinct().toList();
		if (uuids.size() > MAX_MENTIONS) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "멘션은 10명까지 할 수 있습니다.");
		}

		Map<String, AppUser> readers = readersOf(document);
		List<AppUser> targets = new ArrayList<>();
		for (String uuid : uuids) {
			AppUser target = readers.get(uuid);
			if (target == null) {
				throw new BusinessException(ErrorCode.VALIDATION_ERROR, "멘션할 수 없는 사용자: uuid=" + uuid);
			}
			targets.add(target);
		}

		DocumentComment saved = comments.save(DocumentComment.builder()
				.document(document)
				.author(me)
				.body(request.body())
				.build());
		for (AppUser target : targets) {
			mentions.save(CommentMention.builder().comment(saved).user(target).build());
		}

		auditService.log(
				AuditEventType.COMMENT_CREATE,
				AuditResult.SUCCESS,
				me.getId(),
				"DOCUMENT_COMMENT",
				saved.getId(),
				"documentId=" + documentId + ", mentions=" + targets.size()
		);

		return DocumentCommentResponse.from(saved, me.getId(), targets.stream().map(MentionedUser::from).toList());
	}

	@Transactional
	public void delete(AppUser me, Long documentId, Long commentId) {
		accessPolicy.readOrNotFound(me.getId(), documentId);
		DocumentComment comment = comments.findByIdAndDocumentId(commentId, documentId)
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "댓글 없음: commentId=" + commentId));
		assertAuthorOrNotFound(comment, me);

		comments.delete(comment);

		auditService.log(
				AuditEventType.COMMENT_DELETE,
				AuditResult.SUCCESS,
				me.getId(),
				"DOCUMENT_COMMENT",
				commentId,
				"documentId=" + documentId
		);
	}

	// === [FEAT crud] owner:P3 | START ===
	/**
	 * 문서 댓글 수정 — 그 문서를 읽을 수 있고 작성자여야 한다. 권한 판정은 삭제와 같은 assertAuthorOrNotFound
	 * (🟢 OFF: 작성자만, 아니면 404 / 🔴 [VULN 4-3] ON: 남의 댓글도 수정). 본문만 바꾸고 멘션은 그대로 둔다.
	 */
	@Transactional
	public DocumentCommentResponse update(AppUser me, Long documentId, Long commentId, DocumentCommentUpdateRequest request) {
		accessPolicy.readOrNotFound(me.getId(), documentId);
		DocumentComment comment = comments.findByIdAndDocumentId(commentId, documentId)
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "댓글 없음: commentId=" + commentId));
		assertAuthorOrNotFound(comment, me);

		comment.update(request.body());

		auditService.log(
				AuditEventType.COMMENT_UPDATE,
				AuditResult.SUCCESS,
				me.getId(),
				"DOCUMENT_COMMENT",
				commentId,
				"documentId=" + documentId
		);
		return DocumentCommentResponse.from(comment, me.getId(),
				mentionsOf(List.of(comment)).getOrDefault(commentId, List.of()));
	}
	// === [FEAT crud] END ===

	public List<MentionCandidateResponse> mentionCandidates(AppUser me, Long documentId, String q) {
		Document document = accessPolicy.readOrNotFound(me.getId(), documentId);
		String query = q == null ? "" : q.trim();
		if (query.length() > MAX_QUERY_LENGTH) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "멘션 검색어는 20자 이하: length=" + query.length());
		}
		return readersOf(document).values().stream()
				.filter(user -> !user.getId().equals(me.getId()))
				.filter(user -> !user.isAdmin())   // [FEAT rank3] owner:P3 관리자(직급 3)는 멘션 후보에서 뺀다
				.filter(user -> query.isEmpty() || (user.getName() != null && user.getName().contains(query)))
				.limit(MAX_CANDIDATES)
				.map(MentionCandidateResponse::from)
				.toList();
	}

	private Document documentForCommentList(AppUser me, Long documentId) {
		// === [VULN 4-3] guideline:4-3 | owner:P2 | START ===
		if (vulnToggle.on("4-3")) {   // 🔴 INSECURE
			// 열람 권한 확인 생략, 문서 ID만 알면 권한 없는 문서의 댓글도 조회
			return documents.findById(documentId)
					.orElseThrow(() -> new DocumentNotFoundException(documentId));
		} else {                       // 🟢 SECURE
			return accessPolicy.readOrNotFound(me.getId(), documentId);
		}
		// === [VULN 4-3] END ===
	}

	private void assertAuthorOrNotFound(DocumentComment comment, AppUser me) {
		// === [VULN 4-3] guideline:4-3 | owner:P2 | START ===
		if (vulnToggle.on("4-3")) {   // 🔴 INSECURE
			// 작성자 확인 생략, 문서를 볼 수 있으면 남의 댓글도 삭제
			return;
		} else {                       // 🟢 SECURE: 작성자 또는 관리자
			if ((comment.getAuthor() == null || !me.getId().equals(comment.getAuthor().getId()))
					&& !adminOverride(comment, me)) {
				throw new BusinessException(ErrorCode.NOT_FOUND,
						"댓글 삭제 권한 없음: commentId=" + comment.getId() + ", userId=" + me.getId());
			}
		}
		// === [VULN 4-3] END ===
	}

	// === [FEAT admin-content] owner:P3 | START ===
	/** 작성자가 아닌 관리자(직급 3)의 문서 댓글 수정, 삭제. 허용하면 감사 로그에 원래 작성자를 남긴다 */
	private boolean adminOverride(DocumentComment comment, AppUser me) {
		if (!me.isAdmin()) {
			return false;
		}
		auditService.log(AuditEventType.ADMIN_CONTENT_OVERRIDE, AuditResult.SUCCESS, me.getId(), "DOCUMENT_COMMENT",
				comment.getId(), "authorId=" + (comment.getAuthor() != null ? comment.getAuthor().getId() : null));
		return true;
	}
	// === [FEAT admin-content] END ===

	/** 등록자와 초대를 수락한 열람자 중 활성 계정. 키는 uuid(publicId) */
	private Map<String, AppUser> readersOf(Document document) {
		Map<String, AppUser> readers = new LinkedHashMap<>();
		AppUser owner = document.getUploadedBy();
		if (owner != null && owner.isActive()) {
			readers.put(owner.getPublicId(), owner);
		}
		for (DocumentPermission permission : permissions.findByDocumentIdWithUser(document.getId())) {
			AppUser user = permission.getUser();
			if (permission.getStatus() == PermissionStatus.ACCEPTED && user.isActive()) {
				readers.putIfAbsent(user.getPublicId(), user);
			}
		}
		return readers;
	}

	private Map<Long, List<MentionedUser>> mentionsOf(List<DocumentComment> found) {
		if (found.isEmpty()) {
			return Map.of();
		}
		List<Long> ids = found.stream().map(DocumentComment::getId).toList();
		return mentions.findByCommentIdsWithUser(ids).stream()
				.collect(Collectors.groupingBy(
						m -> m.getComment().getId(),
						Collectors.mapping(m -> MentionedUser.from(m.getUser()), Collectors.toList())));
	}
}
