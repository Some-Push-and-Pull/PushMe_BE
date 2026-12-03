// 소유: P2
package com.rookies6.DoQFlowAI.service;

import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.AuditEventType;
import com.rookies6.DoQFlowAI.entity.AuditResult;
import com.rookies6.DoQFlowAI.entity.DocumentVersion;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import com.rookies6.DoQFlowAI.repository.DocumentVersionRepository;
import com.rookies6.DoQFlowAI.security.AccessPolicy;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

/**
 * 전체 버전 ZIP 내려받기 < API 58 >. 그 문서를 볼 수 있는 사람만.
 *
 * <p>안전 분기는 java.util.zip만 쓰고 셸 명령을 쓰지 않는다. zip 안 파일명과 내려받는 파일명은 서버가 정한다.
 */
@Service
@Transactional(readOnly = true)
public class DocumentBundleService {

	private static final Pattern NAME_PATTERN = Pattern.compile("^[A-Za-z0-9-]{1,50}$");
	private static final long MAX_TOTAL_BYTES = 200L * 1024 * 1024;

	private final AccessPolicy accessPolicy;
	private final DocumentVersionRepository versions;
	private final AuditService auditService;
	private final VulnToggle vulnToggle;
	private final Path baseDir;

	public DocumentBundleService(AccessPolicy accessPolicy, DocumentVersionRepository versions,
			AuditService auditService, VulnToggle vulnToggle, @Value("${app.upload-dir}") String uploadDir) {
		this.accessPolicy = accessPolicy;
		this.versions = versions;
		this.auditService = auditService;
		this.vulnToggle = vulnToggle;
		this.baseDir = Path.of(uploadDir).toAbsolutePath().normalize();
	}

	public Bundle bundle(AppUser me, Long documentId, String name, String path) {
		accessPolicy.readOrNotFound(me.getId(), documentId);
		List<DocumentVersion> list = versions.findByDocumentIdOrderByVersionNo(documentId);
		if (list.isEmpty()) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "내려받을 버전 없음: documentId=" + documentId);
		}

		auditService.log(
				AuditEventType.DOCUMENT_BUNDLE_DOWNLOAD,
				AuditResult.SUCCESS,
				me.getId(),
				"DOCUMENT",
				documentId,
				"versions=" + list.size()
		);

		// === [VULN 1-2] guideline:1-2 | owner:P2 | START ===
		if (vulnToggle.on("1-2") && name != null && !name.isBlank()) {   // 🔴 INSECURE
			return tarUnsafe(documentId, name);
		} else {                                                       // 🟢 SECURE
			return zip(documentId, list, baseNameOf(documentId, name), path);
		}
		// === [VULN 1-2] END ===
	}

	private Bundle zip(Long documentId, List<DocumentVersion> list, String baseName, String path) {
		Path documentDir = baseDir.resolve(documentId.toString()).normalize();
		List<ZipItem> items = new ArrayList<>();
		long total = 0;
		for (DocumentVersion version : list) {
			Path file = documentDir.resolve(Integer.toString(version.getVersionNo()))
					.resolve(version.getStoredFilename())
					.normalize();
			if (!file.startsWith(documentDir) || !Files.isRegularFile(file)) {
				continue;
			}
			total += sizeOf(file);
			items.add(new ZipItem(entryNameOf(version), file));
		}
		items.addAll(extraItems(path));
		if (items.isEmpty()) {
			throw new BusinessException(ErrorCode.NOT_FOUND, "묶을 원본 파일 없음: documentId=" + documentId);
		}
		if (total > MAX_TOTAL_BYTES) {
			throw new BusinessException(ErrorCode.FILE_TOO_LARGE, "ZIP 총 크기 초과: bytes=" + total);
		}

		StreamingResponseBody body = out -> {
			ZipOutputStream zip = new ZipOutputStream(out);
			for (ZipItem item : items) {
				zip.putNextEntry(new ZipEntry(item.name()));
				Files.copy(item.path(), zip);
				zip.closeEntry();
			}
			zip.finish();
		};
		return new Bundle(baseName + ".zip", "application/zip", body);
	}

	private List<ZipItem> extraItems(String path) {
		// === [VULN 2-2] guideline:2-2 | owner:P2 | START ===
		if (vulnToggle.on("2-2")) {   // 🔴 INSECURE
			// 요청의 path를 업로드 폴더 기준으로 그대로 풀어 남의 문서 폴더나 폴더 밖 파일까지 함께 묶음
			if (path == null || path.isBlank()) {
				return List.of();
			}
			Path target = baseDir.resolve(path);
			if (Files.isRegularFile(target)) {
				return List.of(new ZipItem("extra/" + target.getFileName(), target));
			}
			if (Files.isDirectory(target)) {
				try (Stream<Path> files = Files.walk(target)) {
					return files.filter(Files::isRegularFile)
							.map(file -> new ZipItem("extra/" + target.relativize(file).toString().replace('\\', '/'), file))
							.toList();
				} catch (IOException e) {
					throw new UncheckedIOException(e);
				}
			}
			return List.of();
		} else {                       // 🟢 SECURE
			// path는 무시하고 DB에 있는 그 문서의 버전만 묶음
			return List.of();
		}
		// === [VULN 2-2] END ===
	}

	// === [VULN 1-2] guideline:1-2 | owner:P2 | START ===
	private Bundle tarUnsafe(Long documentId, String name) {
		Path dir = baseDir.resolve(documentId.toString());
		String archive = "/tmp/" + name + ".tar.gz";
		try {
			Process process = new ProcessBuilder("sh", "-c", "tar -czf " + archive + " -C " + dir + " .")   // 🔴 INSECURE: 명령 주입
					.redirectErrorStream(true)
					.start();
			process.getInputStream().transferTo(OutputStream.nullOutputStream());
			if (!process.waitFor(30, TimeUnit.SECONDS)) {
				process.destroyForcibly();
				throw new BusinessException(ErrorCode.INTERNAL_ERROR, "tar 시간 초과");
			}
		} catch (IOException e) {
			throw new BusinessException(ErrorCode.INTERNAL_ERROR, "tar 실행 실패", e);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new BusinessException(ErrorCode.INTERNAL_ERROR, "tar 중단", e);
		}
		Path result = Path.of(archive);
		if (!Files.isRegularFile(result)) {
			throw new BusinessException(ErrorCode.INTERNAL_ERROR, "tar 결과 없음: " + archive);
		}
		StreamingResponseBody body = out -> {
			try {
				Files.copy(result, out);
			} finally {
				Files.deleteIfExists(result);
			}
		};
		return new Bundle(name + ".tar.gz", "application/gzip", body);
	}
	// === [VULN 1-2] END ===

	private static String baseNameOf(Long documentId, String name) {
		return name != null && NAME_PATTERN.matcher(name).matches() ? name : "document-" + documentId;
	}

	private static String entryNameOf(DocumentVersion version) {
		String original = version.getOriginalFilename() == null ? "file" : version.getOriginalFilename();
		return "v" + version.getVersionNo() + "_" + original.replaceAll("[\\\\/]", "_");
	}

	private static long sizeOf(Path file) {
		try {
			return Files.size(file);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private record ZipItem(String name, Path path) {
	}

	public record Bundle(String filename, String contentType, StreamingResponseBody body) {
	}
}
