// 소유: P2
package com.rookies6.DoQFlowAI.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.rookies6.DoQFlowAI.dto.request.DocumentCreateRequest;
import com.rookies6.DoQFlowAI.dto.response.BulkUploadResponse;
import com.rookies6.DoQFlowAI.dto.response.BulkUploadResponse.Item;
import com.rookies6.DoQFlowAI.dto.response.DocumentCreateResponse;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.DocumentStatus;
import com.rookies6.DoQFlowAI.entity.UserRole;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.exception.ForbiddenException;
import com.rookies6.DoQFlowAI.exception.UploadValidationException;
import com.rookies6.DoQFlowAI.exception.UploadValidationException.Reason;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.multipart.MultipartFile;

/** 문서 일괄 업로드 단위 테스트 < API 59 > — 토글 OFF 기준 */
class DocumentBulkServiceTest {

	@TempDir
	Path uploadDir;

	private DocumentService documentService;
	private VersionService versionService;
	private UploadFileValidator validator;
	private DocumentBulkService service;
	private AppUser leader;
	private AppUser staff;
	private long nextId;

	@BeforeEach
	void setUp() {
		documentService = mock(DocumentService.class);
		versionService = mock(VersionService.class);
		validator = mock(UploadFileValidator.class);
		service = new DocumentBulkService(documentService, versionService, validator,
				mock(AuditService.class), mock(VulnToggle.class), uploadDir.toString());
		leader = user(1L, 2);
		staff = user(2L, 1);
		nextId = 100L;
		when(documentService.create(any(), any(DocumentCreateRequest.class))).thenAnswer(inv ->
				new DocumentCreateResponse(nextId++, 0, DocumentStatus.EMPTY, 0, List.of()));
	}

	private static AppUser user(long id, int rankLevel) {
		AppUser u = AppUser.builder().email("u" + id + "@example.com").passwordHash("FAKE-LAB-HASH")
				.name("u" + id).rankLevel(rankLevel).role(UserRole.USER).build();
		ReflectionTestUtils.setField(u, "id", id);
		return u;
	}

	private static MockMultipartFile file(String name, String text) {
		return new MockMultipartFile("files", name, "text/plain", text.getBytes(StandardCharsets.UTF_8));
	}

	private static MockMultipartFile zip(String... nameAndText) throws IOException {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (ZipOutputStream zip = new ZipOutputStream(bytes, StandardCharsets.UTF_8)) {
			for (int i = 0; i < nameAndText.length; i += 2) {
				zip.putNextEntry(new ZipEntry(nameAndText[i]));
				zip.write(nameAndText[i + 1].getBytes(StandardCharsets.UTF_8));
				zip.closeEntry();
			}
		}
		return new MockMultipartFile("files", "bundle.zip", "application/zip", bytes.toByteArray());
	}

	private static void assertError(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, ErrorCode code) {
		assertThatThrownBy(call)
				.isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).getErrorCode())
				.isEqualTo(code);
	}

	@Test
	void upload_byStaff_403() {
		assertThatThrownBy(() -> service.upload(staff, List.of(file("a.txt", "a"))))
				.isInstanceOf(ForbiddenException.class);
	}

	@Test
	void upload_fileCount_400() {
		List<MultipartFile> eleven = new ArrayList<>();
		for (int i = 0; i < 11; i++) {
			eleven.add(file("f" + i + ".txt", "x" + i));
		}
		assertError(() -> service.upload(leader, eleven), ErrorCode.VALIDATION_ERROR);
		assertError(() -> service.upload(leader, List.of()), ErrorCode.VALIDATION_ERROR);
	}

	@Test
	void upload_zipWithOtherFile_400() throws IOException {
		assertError(() -> service.upload(leader, List.of(zip("a.txt", "a"), file("b.txt", "b"))),
				ErrorCode.VALIDATION_ERROR);
	}

	@Test
	void upload_eachFileBecomesDocument_namedWithoutExtension() {
		BulkUploadResponse result = service.upload(leader, List.of(file("guide.md", "# g"), file("notes.txt", "n")));

		assertThat(result.results()).extracting(Item::success).containsExactly(true, true);
		assertThat(result.results()).extracting(Item::documentId).containsExactly(100L, 101L);
		verify(documentService).create(eq(leader), argThat(r -> r.name().equals("guide")));
		verify(documentService).create(eq(leader), argThat(r -> r.name().equals("notes")));
	}

	@Test
	void upload_invalidFile_failsOnlyThatFile_withoutCreatingDocument() {
		MockMultipartFile png = file("image.png", "not text");
		when(validator.validate(argThat(list -> list.get(0) == png), any())).thenThrow(new UploadValidationException(Reason.INVALID_TYPE));

		BulkUploadResponse result = service.upload(leader, List.of(png, file("ok.txt", "ok")));

		assertThat(result.results().get(0).success()).isFalse();
		assertThat(result.results().get(0).message()).isEqualTo("지원하지 않는 파일 형식입니다.");
		assertThat(result.results().get(1).success()).isTrue();
		verify(documentService, never()).create(any(), argThat(r -> r.name().equals("image")));
	}

	@Test
	void upload_versionFailure_deletesCreatedDocument() {
		when(versionService.uploadBatch(any(), eq(100L), anyList())).thenThrow(new UploadValidationException(Reason.DUPLICATE_CONTENT));

		BulkUploadResponse result = service.upload(leader, List.of(file("dup.txt", "d")));

		assertThat(result.results().get(0).success()).isFalse();
		verify(documentService).delete(leader, 100L);
	}

	@Test
	void upload_zip_dropsFoldersAndBlocksZipSlip() throws IOException {
		BulkUploadResponse result = service.upload(leader, List.of(zip(
				"docs/a.txt", "a",
				"../../zipslip-poc.txt", "evil",
				"inner.zip", "zip")));

		assertThat(result.results()).extracting(Item::filename)
				.containsExactly("a.txt", "../../zipslip-poc.txt", "inner.zip");
		assertThat(result.results()).extracting(Item::success).containsExactly(true, false, false);
		assertThat(result.results().get(1).message()).isEqualTo("허용되지 않는 경로입니다.");
		assertThat(Files.exists(uploadDir.resolve("zipslip-poc.txt"))).isFalse();
		assertThat(Files.exists(uploadDir.getParent().resolve("zipslip-poc.txt"))).isFalse();
	}

	@Test
	void upload_zipWithMoreThanTenFiles_400() throws IOException {
		String[] entries = new String[22];
		for (int i = 0; i < 11; i++) {
			entries[i * 2] = "f" + i + ".txt";
			entries[i * 2 + 1] = "x" + i;
		}
		MockMultipartFile big = zip(entries);

		assertError(() -> service.upload(leader, List.of(big)), ErrorCode.VALIDATION_ERROR);
	}
}
