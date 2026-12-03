// 소유: P2
package com.rookies6.DoQFlowAI.service;

import com.rookies6.DoQFlowAI.config.VulnToggle;
import com.rookies6.DoQFlowAI.dto.request.BoardCommentCreateRequest;
import com.rookies6.DoQFlowAI.dto.request.BoardPostCreateRequest;
import com.rookies6.DoQFlowAI.dto.request.BoardPostUpdateRequest;
import com.rookies6.DoQFlowAI.dto.response.BoardAttachmentResponse;
import com.rookies6.DoQFlowAI.dto.response.BoardCommentResponse;
import com.rookies6.DoQFlowAI.dto.response.BoardPostDetailResponse;
import com.rookies6.DoQFlowAI.dto.response.BoardPostSummaryResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.AuditEventType;
import com.rookies6.DoQFlowAI.entity.AuditResult;
import com.rookies6.DoQFlowAI.entity.BoardAttachment;
import com.rookies6.DoQFlowAI.entity.BoardCategory;
import com.rookies6.DoQFlowAI.entity.BoardComment;
import com.rookies6.DoQFlowAI.entity.BoardPost;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.repository.AppUserRepository;
import com.rookies6.DoQFlowAI.repository.BoardAttachmentRepository;
import com.rookies6.DoQFlowAI.repository.BoardCommentRepository;
import com.rookies6.DoQFlowAI.repository.BoardPostRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BoardService {

	private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
			"pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "zip", "png", "jpg", "jpeg", "gif"
	);
	private static final long MAX_FILE_SIZE = 20L * 1024 * 1024;
	private static final int LEADER_RANK_LEVEL = 2;

	private final BoardPostRepository postRepository;
	private final BoardCommentRepository commentRepository;
	private final BoardAttachmentRepository attachmentRepository;
	private final AppUserRepository userRepository;
	private final AuditService auditService;
	private final VulnToggle vulnToggle;

	@Value("${app.board.upload-dir:uploads/board}")
	private String uploadDir;

	public Page<BoardPostSummaryResponse> getPosts(
			String categoryRaw,
			String keyword,
			String sortRaw,
			int page,
			int size,
			String principalName) {
		BoardCategory category = parseCategory(categoryRaw);
		Long currentUserId = resolveOptionalUserId(principalName);
		Sort sort = resolveSort(sortRaw);
		Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), sort);

		String normalizedKeyword = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
		Page<BoardPost> postPage = postRepository.findAll(pageable);

		List<BoardPost> filtered = postPage.getContent().stream()
				.filter(post -> post.getCategory() == category)
				.filter(post -> normalizedKeyword.isEmpty()
						|| (post.getTitle() != null && post.getTitle().toLowerCase(Locale.ROOT).contains(normalizedKeyword))
						|| (post.getContent() != null && post.getContent().toLowerCase(Locale.ROOT).contains(normalizedKeyword)))
				.toList();

		List<BoardPostSummaryResponse> mapped = filtered.stream()
				.map(post -> BoardPostSummaryResponse.from(
						post,
						currentUserId,
						(int) commentRepository.findAllByPostIdOrderByCreatedAtAscIdAsc(post.getId()).size(),
						(int) attachmentRepository.countByPostId(post.getId())))
				.toList();

		return new org.springframework.data.domain.PageImpl<>(
				mapped,
				pageable,
				mapped.size()
		);
	}

	public BoardPostDetailResponse getPost(Long postId, String principalName) {
		BoardPost post = findPostOrThrow(postId);
		Long currentUserId = resolveOptionalUserId(principalName);
		List<BoardAttachmentResponse> attachments = attachmentRepository.findAllByPostIdOrderByIdAsc(postId).stream()
				.map(BoardAttachmentResponse::from)
				.toList();
		return BoardPostDetailResponse.from(post, currentUserId, attachments);
	}

	@Transactional
	public BoardPostDetailResponse createPost(String categoryRaw, BoardPostCreateRequest request, String principalName) {
		BoardCategory category = parseCategory(categoryRaw);
		AppUser author = requireUser(principalName);

		if (category == BoardCategory.NOTICE && author.getRankLevel() < LEADER_RANK_LEVEL) {
			throw new BusinessException(ErrorCode.FORBIDDEN, "공지사항 작성 권한 없음: userId=" + author.getId());
		}

		// === [VULN 1-2] guideline:1-2 | owner:P2 | START ===
		// 토글 on 시 입력값 정제 생략 분기 자리
		if (vulnToggle.on("1-2")) {
			// 취약 분기 구현 영역
		}
		// === [VULN 1-2] END ===

		BoardPost saved = postRepository.save(BoardPost.builder()
				.category(category)
				.author(author)
				.title(request.title().trim())
				.content(request.content())
				.build());

		auditService.log(
				AuditEventType.BOARD_POST_CREATE,
				AuditResult.SUCCESS,
				author.getId(),
				"BOARD_POST",
				saved.getId(),
				"category=" + category.getPathValue()
		);

		return BoardPostDetailResponse.from(saved, author.getId(), List.of());
	}

	@Transactional
	public BoardPostDetailResponse updatePost(Long postId, BoardPostUpdateRequest request, String principalName) {
		AppUser actor = requireUser(principalName);
		BoardPost post = findPostOrThrow(postId);

		// === [VULN 4-3] guideline:4-3 | owner:P2 | START ===
		boolean bypassOwnerCheck = vulnToggle.on("4-3");
		if (!bypassOwnerCheck && !isAuthor(post.getAuthor(), actor.getId())) {
			throw new BusinessException(ErrorCode.NOT_FOUND, "게시글 수정 권한 없음: postId=" + postId + ", userId=" + actor.getId());
		}
		// === [VULN 4-3] END ===

		post.update(request.title().trim(), request.content());
		List<BoardAttachmentResponse> attachments = attachmentRepository.findAllByPostIdOrderByIdAsc(postId).stream()
				.map(BoardAttachmentResponse::from)
				.toList();

		auditService.log(
				AuditEventType.BOARD_POST_UPDATE,
				AuditResult.SUCCESS,
				actor.getId(),
				"BOARD_POST",
				post.getId(),
				"postId=" + postId
		);

		return BoardPostDetailResponse.from(post, actor.getId(), attachments);
	}

	@Transactional
	public void deletePost(Long postId, String principalName) {
		AppUser actor = requireUser(principalName);
		BoardPost post = findPostOrThrow(postId);

		// === [VULN 4-3] guideline:4-3 | owner:P2 | START ===
		boolean bypassOwnerCheck = vulnToggle.on("4-3");
		if (!bypassOwnerCheck && !isAuthor(post.getAuthor(), actor.getId())) {
			throw new BusinessException(ErrorCode.NOT_FOUND, "게시글 삭제 권한 없음: postId=" + postId + ", userId=" + actor.getId());
		}
		// === [VULN 4-3] END ===

		postRepository.delete(post);

		auditService.log(
				AuditEventType.BOARD_POST_DELETE,
				AuditResult.SUCCESS,
				actor.getId(),
				"BOARD_POST",
				postId,
				"postId=" + postId
		);
	}

	public List<BoardCommentResponse> getComments(Long postId, String principalName) {
		findPostOrThrow(postId);
		Long currentUserId = resolveOptionalUserId(principalName);
		return commentRepository.findAllByPostIdOrderByCreatedAtAscIdAsc(postId).stream()
				.map(comment -> BoardCommentResponse.from(comment, currentUserId))
				.toList();
	}

	@Transactional
	public BoardCommentResponse createComment(Long postId, BoardCommentCreateRequest request, String principalName) {
		AppUser author = requireUser(principalName);
		BoardPost post = findPostOrThrow(postId);

		BoardComment saved = commentRepository.save(BoardComment.builder()
				.post(post)
				.author(author)
				.body(request.body())
				.build());

		auditService.log(
				AuditEventType.BOARD_COMMENT_CREATE,
				AuditResult.SUCCESS,
				author.getId(),
				"BOARD_COMMENT",
				saved.getId(),
				"postId=" + postId
		);

		return BoardCommentResponse.from(saved, author.getId());
	}

	@Transactional
	public void deleteComment(Long commentId, String principalName) {
		AppUser actor = requireUser(principalName);
		BoardComment comment = commentRepository.findById(commentId)
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "댓글 없음: commentId=" + commentId));

		// === [VULN 4-3] guideline:4-3 | owner:P2 | START ===
		boolean bypassOwnerCheck = vulnToggle.on("4-3");
		if (!bypassOwnerCheck && !isAuthor(comment.getAuthor(), actor.getId())) {
			throw new BusinessException(ErrorCode.NOT_FOUND, "댓글 삭제 권한 없음: commentId=" + commentId + ", userId=" + actor.getId());
		}
		// === [VULN 4-3] END ===

		commentRepository.delete(comment);

		auditService.log(
				AuditEventType.BOARD_COMMENT_DELETE,
				AuditResult.SUCCESS,
				actor.getId(),
				"BOARD_COMMENT",
				commentId,
				"commentId=" + commentId
		);
	}

	@Transactional
	public BoardAttachmentResponse uploadAttachment(Long postId, MultipartFile file, String principalName) {
		AppUser actor = requireUser(principalName);
		BoardPost post = findPostOrThrow(postId);

		if (post.getCategory() != BoardCategory.ARCHIVE) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "자료실 게시글만 첨부 가능: postId=" + postId);
		}
		if (!isAuthor(post.getAuthor(), actor.getId())) {
			throw new BusinessException(ErrorCode.NOT_FOUND, "첨부 업로드 권한 없음: postId=" + postId + ", userId=" + actor.getId());
		}
		if (file == null || file.isEmpty()) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "빈 파일 업로드 시도");
		}

		String originalFilename = sanitizeFilename(file.getOriginalFilename());
		String extension = extractExtension(originalFilename);

		// === [VULN 2-1] guideline:2-1 | owner:P2 | START ===
		if (!vulnToggle.on("2-1")) {
			if (file.getSize() > MAX_FILE_SIZE) {
				throw new BusinessException(ErrorCode.FILE_TOO_LARGE, "첨부파일 용량 초과: size=" + file.getSize());
			}
			if (!ALLOWED_EXTENSIONS.contains(extension)) {
				throw new BusinessException(ErrorCode.VALIDATION_ERROR, "허용되지 않는 확장자: ext=" + extension);
			}
		}
		// === [VULN 2-1] END ===

		String storedFilename = UUID.randomUUID() + (extension.isEmpty() ? "" : "." + extension);
		Path baseDir = Paths.get(uploadDir).toAbsolutePath().normalize();
		Path targetPath = baseDir.resolve(storedFilename).normalize();

		if (!targetPath.startsWith(baseDir)) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "잘못된 저장 경로");
		}

		try {
			Files.createDirectories(baseDir);
			Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			throw new BusinessException(ErrorCode.INTERNAL_ERROR, "첨부파일 저장 실패", e);
		}

		String contentType = file.getContentType() != null ? file.getContentType() : "application/octet-stream";
		BoardAttachment saved = attachmentRepository.save(BoardAttachment.builder()
				.post(post)
				.uploadedBy(actor)
				.originalFilename(originalFilename)
				.storedFilename(storedFilename)
				.mimeType(contentType)
				.fileSize(file.getSize())
				.build());

		auditService.log(
				AuditEventType.BOARD_ATTACHMENT_UPLOAD,
				AuditResult.SUCCESS,
				actor.getId(),
				"BOARD_ATTACHMENT",
				saved.getId(),
				"postId=" + postId
		);

		return BoardAttachmentResponse.from(saved);
	}

	public AttachmentDownloadPayload downloadAttachment(Long attachmentId, String principalName) {
		Long actorId = resolveOptionalUserId(principalName);
		BoardAttachment attachment = attachmentRepository.findById(attachmentId)
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "첨부파일 없음: attachmentId=" + attachmentId));

		Path baseDir = Paths.get(uploadDir).toAbsolutePath().normalize();
		Path filePath = baseDir.resolve(attachment.getStoredFilename()).normalize();

		// === [VULN 2-2] guideline:2-2 | owner:P2 | START ===
		if (!vulnToggle.on("2-2") && !filePath.startsWith(baseDir)) {
			throw new BusinessException(ErrorCode.NOT_FOUND, "경로 이탈 시도 차단: attachmentId=" + attachmentId);
		}
		// === [VULN 2-2] END ===

		if (!Files.exists(filePath) || !Files.isReadable(filePath)) {
			throw new BusinessException(ErrorCode.NOT_FOUND, "실제 파일 없음: attachmentId=" + attachmentId);
		}

		try {
			Resource resource = new UrlResource(filePath.toUri());
			auditService.log(
					AuditEventType.BOARD_ATTACHMENT_DOWNLOAD,
					AuditResult.SUCCESS,
					actorId,
					"BOARD_ATTACHMENT",
					attachmentId,
					"attachmentId=" + attachmentId
			);
			return new AttachmentDownloadPayload(
					resource,
					attachment.getOriginalFilename(),
					attachment.getMimeType()
			);
		} catch (IOException e) {
			throw new BusinessException(ErrorCode.INTERNAL_ERROR, "첨부파일 읽기 실패", e);
		}
	}

	private BoardCategory parseCategory(String raw) {
		return BoardCategory.fromPath(raw)
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "잘못된 게시판 카테고리: category=" + raw));
	}

	private BoardPost findPostOrThrow(Long postId) {
		return postRepository.findById(postId)
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "게시글 없음: postId=" + postId));
	}

	private AppUser requireUser(String principalName) {
		if (principalName == null || principalName.isBlank()) {
			throw new BusinessException(ErrorCode.UNAUTHORIZED, "인증 정보 누락");
		}
		return userRepository.findByPublicId(principalName)
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "사용자 조회 실패"));
	}

	private Long resolveOptionalUserId(String principalName) {
		if (principalName == null || principalName.isBlank()) {
			return null;
		}
		return userRepository.findByPublicId(principalName)
				.map(AppUser::getId)
				.orElse(null);
	}

	private boolean isAuthor(AppUser author, Long userId) {
		return author != null && userId != null && userId.equals(author.getId());
	}

	private Sort resolveSort(String sortRaw) {
		if ("oldest".equalsIgnoreCase(sortRaw)) {
			return Sort.by(Sort.Direction.ASC, "createdAt").and(Sort.by(Sort.Direction.ASC, "id"));
		}
		return Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id"));
	}

	private String sanitizeFilename(String rawName) {
		if (rawName == null || rawName.isBlank()) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "파일명 누락");
		}
		String cleaned = Paths.get(rawName).getFileName().toString().replaceAll("[\\r\\n]", "").trim();
		if (cleaned.isEmpty() || cleaned.equals(".") || cleaned.equals("..")) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "잘못된 파일명");
		}
		return cleaned;
	}

	private String extractExtension(String filename) {
		int idx = filename.lastIndexOf('.');
		if (idx < 0 || idx == filename.length() - 1) {
			return "";
		}
		return filename.substring(idx + 1).toLowerCase(Locale.ROOT);
	}

	public record AttachmentDownloadPayload(
			Resource resource,
			String originalFilename,
			String mimeType
	) {
	}
}
