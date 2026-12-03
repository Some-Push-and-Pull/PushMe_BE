// 소유: P2
package com.rookies6.DoQFlowAI.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.DocumentVersion;
import com.rookies6.DoQFlowAI.entity.UserRole;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.DocumentNotFoundException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.DocumentVersionRepository;
import com.rookies6.DoQFlowAI.security.AccessPolicy;
import com.rookies6.DoQFlowAI.service.DocumentBundleService.Bundle;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;

/** 전체 버전 ZIP 단위 테스트 < API 58 > — 토글 OFF 기준 */
class DocumentBundleServiceTest {

	@TempDir
	Path uploadDir;

	private DocumentVersionRepository versions;
	private AccessPolicy accessPolicy;
	private DocumentBundleService service;
	private AppUser me;

	@BeforeEach
	void setUp() throws IOException {
		versions = mock(DocumentVersionRepository.class);
		accessPolicy = mock(AccessPolicy.class);
		service = new DocumentBundleService(accessPolicy, versions, mock(AuditService.class),
				mock(VulnToggle.class), uploadDir.toString());
		me = AppUser.builder().email("me@example.com").passwordHash("FAKE-LAB-HASH")
				.name("me").rankLevel(1).role(UserRole.USER).build();
		ReflectionTestUtils.setField(me, "id", 1L);

		write(uploadDir.resolve("10/1/a1.txt"), "first");
		write(uploadDir.resolve("10/2/b2.txt"), "second");
		write(uploadDir.resolve("20/1/other.txt"), "other document");
		DocumentVersion v1 = version(1, "report.txt", "a1.txt");
		DocumentVersion v2 = version(2, "dir/report.txt", "b2.txt");
		when(versions.findByDocumentIdOrderByVersionNo(10L)).thenReturn(List.of(v1, v2));
	}

	private static void write(Path file, String text) throws IOException {
		Files.createDirectories(file.getParent());
		Files.writeString(file, text);
	}

	private static DocumentVersion version(int no, String original, String stored) {
		DocumentVersion v = mock(DocumentVersion.class);
		when(v.getVersionNo()).thenReturn(no);
		when(v.getOriginalFilename()).thenReturn(original);
		when(v.getStoredFilename()).thenReturn(stored);
		return v;
	}

	private static List<String> entriesOf(Bundle bundle) throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		bundle.body().writeTo(out);
		List<String> names = new ArrayList<>();
		try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(out.toByteArray()), StandardCharsets.UTF_8)) {
			ZipEntry entry;
			while ((entry = zip.getNextEntry()) != null) {
				names.add(entry.getName());
			}
		}
		return names;
	}

	@Test
	void bundle_zipsAllVersions_withServerDecidedNames() throws IOException {
		Bundle bundle = service.bundle(me, 10L, "weekly-report", null);

		assertThat(bundle.filename()).isEqualTo("weekly-report.zip");
		assertThat(bundle.contentType()).isEqualTo("application/zip");
		assertThat(entriesOf(bundle)).containsExactly("v1_report.txt", "v2_dir_report.txt");
	}

	@Test
	void bundle_invalidNameIgnored() {
		assertThat(service.bundle(me, 10L, "x;id>/tmp/pwn;#", null).filename()).isEqualTo("document-10.zip");
		assertThat(service.bundle(me, 10L, null, null).filename()).isEqualTo("document-10.zip");
	}

	@Test
	void bundle_pathParamIgnoredWhenOff() throws IOException {
		Bundle bundle = service.bundle(me, 10L, null, "../20");

		assertThat(entriesOf(bundle)).containsExactly("v1_report.txt", "v2_dir_report.txt");
	}

	@Test
	void bundle_noVersions_400() {
		when(versions.findByDocumentIdOrderByVersionNo(10L)).thenReturn(List.of());

		assertThatThrownBy(() -> service.bundle(me, 10L, null, null))
				.isInstanceOf(BusinessException.class)
				.extracting(e -> ((BusinessException) e).getErrorCode())
				.isEqualTo(ErrorCode.VALIDATION_ERROR);
	}

	@Test
	void bundle_unreadableDocument_404() {
		when(accessPolicy.readOrNotFound(1L, 20L)).thenThrow(new DocumentNotFoundException(20L));

		assertThatThrownBy(() -> service.bundle(me, 20L, null, null)).isInstanceOf(DocumentNotFoundException.class);
	}
}
