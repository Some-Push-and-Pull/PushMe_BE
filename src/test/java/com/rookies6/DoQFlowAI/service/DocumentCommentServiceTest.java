// 소유: P2
package com.rookies6.DoQFlowAI.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.rookies6.DoQFlowAI.dto.request.DocumentCommentCreateRequest;
import com.rookies6.DoQFlowAI.dto.request.DocumentCommentUpdateRequest;
import com.rookies6.DoQFlowAI.dto.response.DocumentCommentResponse;
import com.rookies6.DoQFlowAI.dto.response.MentionCandidateResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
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
import java.util.List;
import java.util.Optional;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/** 문서 댓글과 멘션 단위 테스트 < API 53~56 > — 토글 OFF 기준 */
class DocumentCommentServiceTest {

	private DocumentCommentRepository comments;
	private CommentMentionRepository mentions;
	private DocumentPermissionRepository permissions;
	private AccessPolicy accessPolicy;
	private VulnToggle vulnToggle;
	private DocumentCommentService service;
	private AppUser owner;
	private AppUser reader;
	private AppUser stranger;
	private Document document;

	@BeforeEach
	void setUp() {
		comments = mock(DocumentCommentRepository.class);
		mentions = mock(CommentMentionRepository.class);
		permissions = mock(DocumentPermissionRepository.class);
		accessPolicy = mock(AccessPolicy.class);
		service = new DocumentCommentService(comments, mentions, mock(DocumentRepository.class), permissions,
				accessPolicy, mock(AuditService.class), vulnToggle = mock(VulnToggle.class));

		owner = user(1L, "owner", 2);
		reader = user(2L, "reader", 1);
		stranger = user(3L, "stranger", 1);

		document = Document.builder().name("문서").description("설명").uploadedBy(owner).build();
		ReflectionTestUtils.setField(document, "id", 10L);
		when(accessPolicy.readOrNotFound(1L, 10L)).thenReturn(document);
		when(accessPolicy.readOrNotFound(2L, 10L)).thenReturn(document);
		when(accessPolicy.readOrNotFound(3L, 10L)).thenThrow(new DocumentNotFoundException(10L));

		DocumentPermission accepted = DocumentPermission.builder().document(document).user(reader).grantedBy(owner).build();
		ReflectionTestUtils.setField(accepted, "status", PermissionStatus.ACCEPTED);
		when(permissions.findByDocumentIdWithUser(10L)).thenReturn(List.of(accepted));
		when(comments.save(any(DocumentComment.class))).thenAnswer(inv -> {
			DocumentComment saved = inv.getArgument(0);
			ReflectionTestUtils.setField(saved, "id", 100L);
			return saved;
		});
	}

	private AppUser user(long id, String name, int rankLevel) {
		AppUser u = AppUser.builder().email(name + "@example.com").passwordHash("FAKE-LAB-HASH")
				.name(name).rankLevel(rankLevel).build();
		ReflectionTestUtils.setField(u, "id", id);
		return u;
	}

	private static void assertError(ThrowingCallable call, ErrorCode code) {
		assertThatThrownBy(call)
				.isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).getErrorCode())
				.isEqualTo(code);
	}

	@Test
	void list_unreadableDocument_404() {
		assertThatThrownBy(() -> service.list(stranger, 10L)).isInstanceOf(DocumentNotFoundException.class);
		verify(comments, never()).findByDocumentIdOrderByCreatedAtAscIdAsc(any());
	}

	@Test
	void list_returnsNameAndRankOnly_withMentions() {
		DocumentComment c = DocumentComment.builder().document(document).author(reader).body("확인 부탁드립니다").build();
		ReflectionTestUtils.setField(c, "id", 5L);
		when(comments.findByDocumentIdOrderByCreatedAtAscIdAsc(10L)).thenReturn(List.of(c));
		when(mentions.findByCommentIdsWithUser(List.of(5L)))
				.thenReturn(List.of(CommentMention.builder().comment(c).user(owner).build()));

		List<DocumentCommentResponse> result = service.list(owner, 10L);

		assertThat(result).hasSize(1);
		DocumentCommentResponse item = result.get(0);
		assertThat(item.commentId()).isEqualTo(5L);
		assertThat(item.authorName()).isEqualTo("reader");
		assertThat(item.mine()).isFalse();
		assertThat(item.mentions()).extracting(DocumentCommentResponse.MentionedUser::name).containsExactly("owner");
	}

	@Test
	void create_withReaderMention_savesMention() {
		var request = new DocumentCommentCreateRequest("@owner 확인 부탁드립니다", List.of(owner.getPublicId(), owner.getPublicId()));

		DocumentCommentResponse result = service.create(reader, 10L, request);

		assertThat(result.commentId()).isEqualTo(100L);
		assertThat(result.mine()).isTrue();
		assertThat(result.mentions()).extracting(DocumentCommentResponse.MentionedUser::name).containsExactly("owner");
		verify(mentions, times(1)).save(any(CommentMention.class));
	}

	@Test
	void create_mentionUserWhoCannotRead_400() {
		var request = new DocumentCommentCreateRequest("본문", List.of(stranger.getPublicId()));

		assertError(() -> service.create(owner, 10L, request), ErrorCode.VALIDATION_ERROR);
		verify(comments, never()).save(any());
	}

	@Test
	void create_moreThanTenMentions_400() {
		List<String> uuids = new ArrayList<>();
		for (int i = 0; i < 11; i++) {
			uuids.add("uuid-" + i);
		}

		assertError(() -> service.create(owner, 10L, new DocumentCommentCreateRequest("본문", uuids)),
				ErrorCode.VALIDATION_ERROR);
	}

	@Test
	void create_unreadableDocument_404() {
		assertThatThrownBy(() -> service.create(stranger, 10L, new DocumentCommentCreateRequest("본문", List.of())))
				.isInstanceOf(DocumentNotFoundException.class);
	}

	@Test
	void delete_byOtherUser_404() {
		DocumentComment c = DocumentComment.builder().document(document).author(owner).body("본문").build();
		ReflectionTestUtils.setField(c, "id", 5L);
		when(comments.findByIdAndDocumentId(5L, 10L)).thenReturn(Optional.of(c));

		assertError(() -> service.delete(reader, 10L, 5L), ErrorCode.NOT_FOUND);
		verify(comments, never()).delete(any());
	}

	@Test
	void delete_byAuthor_deletes() {
		DocumentComment c = DocumentComment.builder().document(document).author(reader).body("본문").build();
		ReflectionTestUtils.setField(c, "id", 5L);
		when(comments.findByIdAndDocumentId(5L, 10L)).thenReturn(Optional.of(c));

		service.delete(reader, 10L, 5L);

		verify(comments).delete(c);
	}

	// === [FEAT crud] owner:P3 | START ===
	private DocumentComment comment(long id, AppUser author) {
		DocumentComment c = DocumentComment.builder().document(document).author(author).body("원래 댓글").build();
		ReflectionTestUtils.setField(c, "id", id);
		when(comments.findByIdAndDocumentId(id, 10L)).thenReturn(Optional.of(c));
		return c;
	}

	@Test
	void update_byAuthor_changesBodyAndSetsUpdatedAt() {
		DocumentComment c = comment(5L, reader);
		assertThat(c.getUpdatedAt()).isNull();

		DocumentCommentResponse res = service.update(reader, 10L, 5L, new DocumentCommentUpdateRequest("고친 댓글"));

		assertThat(c.getBody()).isEqualTo("고친 댓글");
		assertThat(c.getUpdatedAt()).isNotNull();
		assertThat(res.updatedAt()).isNotNull();
		assertThat(res.mine()).isTrue();
	}

	@Test
	void update_byOtherUser_404_andBodyUnchanged() {
		DocumentComment c = comment(5L, owner);

		assertError(() -> service.update(reader, 10L, 5L, new DocumentCommentUpdateRequest("남이 고침")),
				ErrorCode.NOT_FOUND);
		assertThat(c.getBody()).isEqualTo("원래 댓글");
		assertThat(c.getUpdatedAt()).isNull();
	}

	@Test
	void update_unreadableDocument_404() {
		comment(5L, stranger);

		assertThatThrownBy(() -> service.update(stranger, 10L, 5L, new DocumentCommentUpdateRequest("x")))
				.isInstanceOf(DocumentNotFoundException.class);
	}

	@Test
	void update_vuln43On_otherUserCanEdit() {
		when(vulnToggle.on("4-3")).thenReturn(true);
		DocumentComment c = comment(5L, owner);

		service.update(reader, 10L, 5L, new DocumentCommentUpdateRequest("남이 고침"));

		assertThat(c.getBody()).isEqualTo("남이 고침");
	}
	// === [FEAT crud] END ===

	@Test
	void mentionCandidates_excludesMeAndFiltersByName() {
		List<MentionCandidateResponse> all = service.mentionCandidates(reader, 10L, null);
		List<MentionCandidateResponse> filtered = service.mentionCandidates(owner, 10L, "rea");

		assertThat(all).extracting(MentionCandidateResponse::name).containsExactly("owner");
		assertThat(filtered).extracting(MentionCandidateResponse::name).containsExactly("reader");
		assertThat(filtered.get(0).uuid()).isEqualTo(reader.getPublicId());
	}

	// === [FEAT rank3] owner:P3 | START ===
	@Test
	void mentionCandidates_excludesAdmin() {
		AppUser admin = user(9L, "admin", 3);
		DocumentPermission reader = DocumentPermission.builder().document(document).user(this.reader).grantedBy(owner).build();
		DocumentPermission adminPerm = DocumentPermission.builder().document(document).user(admin).grantedBy(owner).build();
		ReflectionTestUtils.setField(reader, "status", PermissionStatus.ACCEPTED);
		ReflectionTestUtils.setField(adminPerm, "status", PermissionStatus.ACCEPTED);
		when(permissions.findByDocumentIdWithUser(10L)).thenReturn(List.of(reader, adminPerm));

		List<MentionCandidateResponse> all = service.mentionCandidates(owner, 10L, null);

		assertThat(all).extracting(MentionCandidateResponse::name).containsExactly("reader");
	}
	// === [FEAT rank3] END ===

	@Test
	void mentionCandidates_queryOver20_400() {
		assertError(() -> service.mentionCandidates(owner, 10L, "a".repeat(21)), ErrorCode.VALIDATION_ERROR);
	}
	// === [FEAT admin-content] owner:P3 | START ===

	@Test
	void admin_canDeleteOthersComment() {
		AppUser admin = user(9L, "admin", 3);
		when(accessPolicy.readOrNotFound(9L, 10L)).thenReturn(document);
		DocumentComment c = DocumentComment.builder().document(document).author(reader).body("본문").build();
		ReflectionTestUtils.setField(c, "id", 5L);
		when(comments.findByIdAndDocumentId(5L, 10L)).thenReturn(Optional.of(c));

		service.delete(admin, 10L, 5L);

		verify(comments).delete(c);
	}
	// === [FEAT admin-content] END ===
}
