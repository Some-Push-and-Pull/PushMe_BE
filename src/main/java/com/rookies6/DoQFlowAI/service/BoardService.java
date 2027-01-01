// 소유: P2
package com.rookies6.DoQFlowAI.service;

import com.rookies6.DoQFlowAI.dto.request.BoardCommentCreateRequest;
import com.rookies6.DoQFlowAI.dto.request.BoardCommentUpdateRequest;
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
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.AppUserRepository;
import com.rookies6.DoQFlowAI.repository.BoardAttachmentRepository;
import com.rookies6.DoQFlowAI.repository.BoardCommentRepository;
import com.rookies6.DoQFlowAI.repository.BoardPostRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
			"pdf", "docx", "txt", "md", "csv", "json", "xml", "yaml", "yml", "log"
	);
	private static final long MAX_FILE_SIZE = 20L * 1024 * 1024;
	private static final int MAX_ATTACHMENTS_PER_POST = 10;
	private static final int MAX_FILENAME_LENGTH = 255;
	private static final int MAX_PAGE_SIZE = 50;
	private static final int LEADER_RANK_LEVEL = 2;
	private static final Map<String, Sort> SORT_WHITELIST = Map.of(
			"createdAt,desc", Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id")),
			"createdAt,asc", Sort.by(Sort.Direction.ASC, "createdAt").and(Sort.by(Sort.Direction.ASC, "id")),
			"title,asc", Sort.by(Sort.Direction.ASC, "title").and(Sort.by(Sort.Direction.DESC, "id"))
	);

	private final BoardPostRepository postRepository;
	private final BoardCommentRepository commentRepository;
	private final BoardAttachmentRepository attachmentRepository;
	private final AppUserRepository userRepository;
	private final AuditService auditService;
	private final BoardPostNativeSearch nativeSearch;
	private final VulnToggle vulnToggle;

	/** 화면(BOARD_LIMITS)과 같은 검색어 최대 글자 수 (1-6) */
	private static final int MAX_KEYWORD_LENGTH = 50;

	@Value("${app.board.upload-dir:uploads/board}")
	private String uploadDir;

	public Page<BoardPostSummaryResponse> getPosts(
			String categoryRaw,
			String keyword,
			String sortRaw,
			int page,
			int size,
			String principalName) {
		Pageable pageable = resolvePageable(sortRaw, page, size);
		String normalizedKeyword = (keyword == null || keyword.isBlank()) ? null : keyword.trim();

		Page<BoardPost> posts;
		// === [VULN 1-2] guideline:1-2 | owner:P2 | START ===
		if (vulnToggle.on("1-2")) {   // 🔴 INSECURE
			posts = nativeSearch.searchUnsafe(categoryRaw, keyword, pageable, userSort(pageable));
		} else {                       // 🟢 SECURE
			if (normalizedKeyword != null && normalizedKeyword.length() > MAX_KEYWORD_LENGTH) {
				throw new BusinessException(ErrorCode.VALIDATION_ERROR,
						"keyword too long: " + normalizedKeyword.length());
			}
			posts = postRepository.search(parseCategory(categoryRaw), normalizedKeyword, pageable);
		}
		// === [VULN 1-2] END ===

		boolean exposeAuthorEmail = exposeAuthorEmail();
		return posts.map(post -> BoardPostSummaryResponse.from(
				post,
				(int) commentRepository.countByPostId(post.getId()),
				(int) attachmentRepository.countByPostId(post.getId()),
				exposeAuthorEmail));
	}

	public BoardPostDetailResponse getPost(Long postId, String principalName) {
		BoardPost post = findPostOrThrow(postId);
		Long currentUserId = resolveOptionalUserId(principalName);
		return BoardPostDetailResponse.from(post, currentUserId, attachmentsOf(postId), exposeAuthorEmail());
	}

	@Transactional
	public BoardPostDetailResponse createPost(String categoryRaw, BoardPostCreateRequest request, String principalName) {
		BoardCategory category = parseCategory(categoryRaw);
		AppUser author = requireUser(principalName);

		if (category == BoardCategory.NOTICE && author.getRankLevel() < LEADER_RANK_LEVEL) {
			throw new BusinessException(ErrorCode.FORBIDDEN, "공지사항 작성 권한 없음: userId=" + author.getId());
		}

		BoardPost saved = postRepository.save(BoardPost.builder()
				.category(category)
				.author(author)
				.title(request.title().trim())
				.content(request.body())
				.build());

		auditService.log(
				AuditEventType.BOARD_POST_CREATE,
				AuditResult.SUCCESS,
				author.getId(),
				"BOARD_POST",
				saved.getId(),
				"category=" + category.getPathValue()
		);

		return BoardPostDetailResponse.from(saved, author.getId(), List.of(), exposeAuthorEmail());
	}

	@Transactional
	public BoardPostDetailResponse updatePost(Long postId, BoardPostUpdateRequest request, String principalName) {
		AppUser actor = requireUser(principalName);
		BoardPost post = findPostOrThrow(postId);
		assertAuthorOrNotFound(post.getAuthor(), actor,
				"게시글 수정 권한 없음: postId=" + postId + ", userId=" + actor.getId());

		if (request.title() == null && request.body() == null) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "수정할 제목 또는 본문을 입력해 주세요.");
		}
		if (request.title() != null && request.title().isBlank()) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "제목을 입력해 주세요.");
		}
		if (request.body() != null && request.body().isBlank()) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "내용을 입력해 주세요.");
		}

		post.update(request.title() == null ? null : request.title().trim(), request.body());

		auditService.log(
				AuditEventType.BOARD_POST_UPDATE,
				AuditResult.SUCCESS,
				actor.getId(),
				"BOARD_POST",
				post.getId(),
				"postId=" + postId
		);

		return BoardPostDetailResponse.from(post, actor.getId(), attachmentsOf(postId), exposeAuthorEmail());
	}

	@Transactional
	public void deletePost(Long postId, String principalName) {
		AppUser actor = requireUser(principalName);
		BoardPost post = findPostOrThrow(postId);
		assertAuthorOrNotFound(post.getAuthor(), actor,
				"게시글 삭제 권한 없음: postId=" + postId + ", userId=" + actor.getId());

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
		boolean exposeAuthorEmail = exposeAuthorEmail();
		return commentRepository.findAllByPostIdOrderByCreatedAtAscIdAsc(postId).stream()
				.map(comment -> BoardCommentResponse.from(comment, currentUserId, exposeAuthorEmail))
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

		return BoardCommentResponse.from(saved, author.getId(), exposeAuthorEmail());
	}

	// === [FEAT crud] owner:P3 | START ===
	/**
	 * 게시판 댓글 수정. 권한 판정은 삭제와 같은 assertAuthorOrNotFound를 쓴다
	 * (🟢 OFF: 작성자만, 아니면 404 / 🔴 [VULN 4-3] ON: 남의 댓글도 수정).
	 */
	@Transactional
	public BoardCommentResponse updateComment(Long commentId, BoardCommentUpdateRequest request, String principalName) {
		AppUser actor = requireUser(principalName);
		BoardComment comment = commentRepository.findById(commentId)
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "댓글 없음: commentId=" + commentId));
		assertAuthorOrNotFound(comment.getAuthor(), actor,
				"댓글 수정 권한 없음: commentId=" + commentId + ", userId=" + actor.getId());

		comment.update(request.body());

		auditService.log(
				AuditEventType.BOARD_COMMENT_UPDATE,
				AuditResult.SUCCESS,
				actor.getId(),
				"BOARD_COMMENT",
				commentId,
				"commentId=" + commentId
		);

		return BoardCommentResponse.from(comment, actor.getId(), exposeAuthorEmail());
	}
	// === [FEAT crud] END ===

	@Transactional
	public void deleteComment(Long commentId, String principalName) {
		AppUser actor = requireUser(principalName);
		BoardComment comment = commentRepository.findById(commentId)
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "댓글 없음: commentId=" + commentId));
		assertAuthorOrNotFound(comment.getAuthor(), actor,
				"댓글 삭제 권한 없음: commentId=" + commentId + ", userId=" + actor.getId());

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
	public List<BoardAttachmentResponse> uploadAttachments(Long postId, List<MultipartFile> files, String principalName) {
		AppUser actor = requireUser(principalName);
		BoardPost post = findPostOrThrow(postId);

		if (post.getCategory() != BoardCategory.ARCHIVE) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "자료실 게시글에만 파일을 첨부할 수 있습니다.");
		}
		assertAuthorOrNotFound(post.getAuthor(), actor,
				"첨부 업로드 권한 없음: postId=" + postId + ", userId=" + actor.getId());

		if (files == null || files.isEmpty()) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "첨부할 파일을 선택해 주세요.");
		}
		if (files.size() > MAX_ATTACHMENTS_PER_POST) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "한 번에 최대 10개까지 올릴 수 있습니다.");
		}
		if (attachmentRepository.countByPostId(postId) + files.size() > MAX_ATTACHMENTS_PER_POST) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "첨부는 게시글당 10개까지 올릴 수 있습니다.");
		}

		List<String> filenames = new ArrayList<>();
		for (MultipartFile file : files) {
			if (file == null || file.isEmpty()) {
				throw new BusinessException(ErrorCode.VALIDATION_ERROR, "빈 파일은 올릴 수 없습니다.");
			}
			String originalFilename = sanitizeFilename(file.getOriginalFilename());
			validateAttachment(file, originalFilename);
			filenames.add(originalFilename);
		}

		Path baseDir = Paths.get(uploadDir).toAbsolutePath().normalize();
		List<Path> written = new ArrayList<>();
		List<BoardAttachmentResponse> results = new ArrayList<>();
		try {
			Files.createDirectories(baseDir);
			for (int i = 0; i < files.size(); i++) {
				MultipartFile file = files.get(i);
				String originalFilename = filenames.get(i);
				String extension = extractExtension(originalFilename);
				String storedFilename = UUID.randomUUID() + (extension.isEmpty() ? "" : "." + extension);
				Path targetPath = baseDir.resolve(storedFilename).normalize();
				if (!targetPath.startsWith(baseDir)) {
					throw new BusinessException(ErrorCode.VALIDATION_ERROR, "잘못된 저장 경로");
				}

				Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);
				written.add(targetPath);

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
				results.add(BoardAttachmentResponse.from(saved));
			}
		} catch (IOException e) {
			deleteQuietly(written);
			throw new BusinessException(ErrorCode.INTERNAL_ERROR, "첨부파일 저장 실패", e);
		} catch (RuntimeException e) {
			deleteQuietly(written);
			throw e;
		}
		return results;
	}

	public AttachmentDownloadPayload downloadAttachment(Long attachmentId, String path, String principalName) {
		resolveOptionalUserId(principalName);
		BoardAttachment attachment = attachmentRepository.findById(attachmentId)
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "첨부파일 없음: attachmentId=" + attachmentId));

		Path baseDir = Paths.get(uploadDir).toAbsolutePath().normalize();
		Path filePath = resolveDownloadPath(baseDir, attachment, path);

		if (!Files.isRegularFile(filePath) || !Files.isReadable(filePath)) {
			throw new BusinessException(ErrorCode.NOT_FOUND, "실제 파일 없음: attachmentId=" + attachmentId);
		}

		try {
			Resource resource = new UrlResource(filePath.toUri());
			return new AttachmentDownloadPayload(
					resource,
					attachment.getOriginalFilename(),
					attachment.getMimeType()
			);
		} catch (IOException e) {
			throw new BusinessException(ErrorCode.INTERNAL_ERROR, "첨부파일 읽기 실패", e);
		}
	}

	private Pageable resolvePageable(String sortRaw, int page, int size) {
		// === [VULN 1-3] guideline:1-3 | owner:P2 | START ===
		if (vulnToggle.on("1-3")) {   // 🔴 INSECURE
			String[] parts = (sortRaw == null ? "createdAt,desc" : sortRaw).split(",");
			Sort.Direction direction = parts.length > 1 && "asc".equalsIgnoreCase(parts[1].trim())
					? Sort.Direction.ASC
					: Sort.Direction.DESC;
			return PageRequest.of(Math.max(page, 0), Math.max(size, 1), Sort.by(direction, parts[0].trim()));
		} else {                       // 🟢 SECURE
			Sort sort = SORT_WHITELIST.get(sortRaw);
			if (sort == null) {
				throw new BusinessException(ErrorCode.VALIDATION_ERROR, "허용되지 않는 정렬 값입니다: sort=" + sortRaw);
			}
			if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
				throw new BusinessException(ErrorCode.VALIDATION_ERROR,
						"페이지 범위가 올바르지 않습니다: page=" + page + ", size=" + size);
			}
			return PageRequest.of(page, size, sort);
		}
		// === [VULN 1-3] END ===
	}

	private Sort userSort(Pageable pageable) {
		// === [VULN 1-3] guideline:1-3 | owner:P2 | START ===
		if (vulnToggle.on("1-3")) {   // 🔴 INSECURE
			// 1-2 네이티브 쿼리에도 사용자가 보낸 정렬을 그대로 넘긴다
			return pageable.getSort();
		} else {                       // 🟢 SECURE
			// 1-2 단독 ON은 기존처럼 고정 정렬
			return Sort.unsorted();
		}
		// === [VULN 1-3] END ===
	}

	private void assertAuthorOrNotFound(AppUser author, AppUser actor, String logMessage) {
		// === [VULN 4-3] guideline:4-3 | owner:P2 | START ===
		if (vulnToggle.on("4-3")) {   // 🔴 INSECURE
			return;
		} else {                       // 🟢 SECURE: 작성자 또는 관리자
			if (!isAuthor(author, actor.getId()) && !adminOverride(author, actor, logMessage)) {
				throw new BusinessException(ErrorCode.NOT_FOUND, logMessage);
			}
		}
		// === [VULN 4-3] END ===
	}

	private void validateAttachment(MultipartFile file, String filename) {
		// === [VULN 2-1] guideline:2-1 | owner:P2 | START ===
		if (vulnToggle.on("2-1")) {   // 🔴 INSECURE
			return;
		} else {                       // 🟢 SECURE
			if (file.getSize() > MAX_FILE_SIZE) {
				throw new BusinessException(ErrorCode.FILE_TOO_LARGE, "파일 크기가 20MB를 초과합니다.");
			}
			if (!ALLOWED_EXTENSIONS.contains(extractExtension(filename))) {
				throw new BusinessException(ErrorCode.VALIDATION_ERROR,
						"허용되지 않는 확장자입니다. pdf, docx, txt, md, csv, json, xml, yaml, yml, log만 올릴 수 있습니다.");
			}
		}
		// === [VULN 2-1] END ===
	}

	private Path resolveDownloadPath(Path baseDir, BoardAttachment attachment, String path) {
		// === [VULN 2-2] guideline:2-2 | owner:P2 | START ===
		if (vulnToggle.on("2-2")) {   // 🔴 INSECURE
			String target = (path != null && !path.isBlank()) ? path : attachment.getStoredFilename();
			return baseDir.resolve(target);
		} else {                       // 🟢 SECURE
			Path filePath = baseDir.resolve(attachment.getStoredFilename()).normalize();
			if (!filePath.startsWith(baseDir)) {
				throw new BusinessException(ErrorCode.NOT_FOUND, "경로 이탈 시도 차단: attachmentId=" + attachment.getId());
			}
			return filePath;
		}
		// === [VULN 2-2] END ===
	}

	private boolean exposeAuthorEmail() {
		// === [VULN 5-2] guideline:5-2 | owner:P2 | START ===
		if (vulnToggle.on("5-2")) {   // 🔴 INSECURE
			return true;
		} else {                       // 🟢 SECURE
			return false;
		}
		// === [VULN 5-2] END ===
	}

	private List<BoardAttachmentResponse> attachmentsOf(Long postId) {
		return attachmentRepository.findAllByPostIdOrderByIdAsc(postId).stream()
				.map(BoardAttachmentResponse::from)
				.toList();
	}

	private void deleteQuietly(List<Path> paths) {
		for (Path path : paths) {
			try {
				Files.deleteIfExists(path);
			} catch (IOException ignored) {
			}
		}
	}

	private BoardCategory parseCategory(String raw) {
		return BoardCategory.fromPath(raw)
				.orElseThrow(() -> new BusinessException(ErrorCode.VALIDATION_ERROR, "잘못된 게시판 카테고리입니다: category=" + raw));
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

	// === [FEAT admin-content] owner:P3 | START ===
	/** 작성자가 아닌 관리자(직급 3)의 수정, 삭제. 허용하면 감사 로그에 원래 작성자를 남긴다 */
	private boolean adminOverride(AppUser author, AppUser actor, String context) {
		if (!actor.isAdmin()) {
			return false;
		}
		// context 예: "게시글 삭제 권한 없음: postId=5, userId=9" → "게시글 삭제, authorId=1, postId=5, userId=9"
		int colon = context.indexOf(':');
		String action = (colon < 0 ? context : context.substring(0, colon)).replace(" 권한 없음", "");
		String ids = colon < 0 ? "" : ", " + context.substring(colon + 1).trim();
		auditService.log(AuditEventType.ADMIN_CONTENT_OVERRIDE, AuditResult.SUCCESS, actor.getId(), "BOARD", null,
				action + ", authorId=" + (author != null ? author.getId() : null) + ids);
		return true;
	}
	// === [FEAT admin-content] END ===

	private boolean isAuthor(AppUser author, Long userId) {
		return author != null && userId != null && userId.equals(author.getId());
	}

	private String sanitizeFilename(String rawName) {
		if (rawName == null || rawName.isBlank()) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "파일명이 올바르지 않습니다.");
		}
		String cleaned;
		try {
			cleaned = Paths.get(rawName).getFileName().toString().replaceAll("[\\r\\n]", "").trim();
		} catch (InvalidPathException e) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "파일명이 올바르지 않습니다.");
		}
		if (cleaned.isEmpty() || cleaned.equals(".") || cleaned.equals("..")) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "파일명이 올바르지 않습니다.");
		}
		if (cleaned.length() > MAX_FILENAME_LENGTH) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "파일명은 255자 이하여야 합니다.");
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
