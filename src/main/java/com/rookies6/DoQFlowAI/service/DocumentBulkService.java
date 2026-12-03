// 소유: P2
package com.rookies6.DoQFlowAI.service;

import com.rookies6.DoQFlowAI.dto.request.DocumentCreateRequest;
import com.rookies6.DoQFlowAI.dto.response.BulkUploadResponse;
import com.rookies6.DoQFlowAI.dto.response.BulkUploadResponse.Item;
import com.rookies6.DoQFlowAI.entity.AppUser;
import com.rookies6.DoQFlowAI.entity.AuditEventType;
import com.rookies6.DoQFlowAI.entity.AuditResult;
import com.rookies6.DoQFlowAI.exception.BusinessException;
import com.rookies6.DoQFlowAI.exception.ErrorCode;
import com.rookies6.DoQFlowAI.exception.ForbiddenException;
import com.rookies6.DoQFlowAI.exception.UploadValidationException;
import com.rookies6.DoQFlowAI.lab.VulnToggle;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * 문서 일괄 업로드 < API 59 >. 팀장만. 파일 1~10개 또는 zip 1개를 받아 파일마다 새 문서로 등록한다.
 *
 * <p>기존 업로드 API는 건드리지 않고 DocumentService.create와 VersionService.uploadBatch를 그대로 부른다.
 * 파일 하나가 실패해도 나머지는 계속하고, 문서를 만든 뒤 버전 등록이 실패하면 그 문서는 지운다.
 */
@Service
public class DocumentBulkService {

	private static final int LEADER_RANK_LEVEL = 2;
	private static final int MAX_FILES = 10;
	private static final int MAX_ZIP_ENTRIES = 10;
	private static final long MAX_ZIP_TOTAL_BYTES = 50L * 1024 * 1024;
	private static final long MAX_ZIP_RATIO = 100;
	private static final int MAX_NAME_LENGTH = 200;

	private final DocumentService documentService;
	private final VersionService versionService;
	private final UploadFileValidator validator;
	private final AuditService auditService;
	private final VulnToggle vulnToggle;
	private final Path baseDir;

	public DocumentBulkService(DocumentService documentService, VersionService versionService,
			UploadFileValidator validator, AuditService auditService, VulnToggle vulnToggle,
			@Value("${app.upload-dir}") String uploadDir) {
		this.documentService = documentService;
		this.versionService = versionService;
		this.validator = validator;
		this.auditService = auditService;
		this.vulnToggle = vulnToggle;
		this.baseDir = Path.of(uploadDir).toAbsolutePath().normalize();
	}

	public BulkUploadResponse upload(AppUser me, List<MultipartFile> files) {
		if (me.getRankLevel() < LEADER_RANK_LEVEL) {
			throw new ForbiddenException("bulk upload requires leader: userId=" + me.getId());
		}
		if (files == null || files.isEmpty() || files.size() > MAX_FILES) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "일괄 업로드 파일 개수 오류: count=" + (files == null ? 0 : files.size()));
		}

		List<BulkItem> items;
		if (files.stream().anyMatch(f -> isZip(f.getOriginalFilename()))) {
			if (files.size() != 1) {
				throw new BusinessException(ErrorCode.VALIDATION_ERROR, "zip은 다른 파일과 함께 올릴 수 없음");
			}
			items = expandZip(files.get(0));
		} else {
			items = files.stream().map(f -> BulkItem.ok(f.getOriginalFilename(), f)).toList();
		}

		List<Item> results = items.stream().map(item -> register(me, item)).toList();
		long success = results.stream().filter(Item::success).count();

		auditService.log(
				AuditEventType.DOCUMENT_BULK_UPLOAD,
				AuditResult.SUCCESS,
				me.getId(),
				"DOCUMENT",
				null,
				"files=" + results.size() + ", success=" + success
		);
		return new BulkUploadResponse(results);
	}

	private Item register(AppUser me, BulkItem item) {
		String filename = item.filename() == null ? "" : item.filename();
		if (item.error() != null) {
			return Item.fail(filename, item.error());
		}
		if (isZip(filename)) {
			return Item.fail(filename, "zip 안의 zip은 올릴 수 없습니다.");
		}
		if (item.file() == null || item.file().isEmpty()) {
			return Item.fail(filename, "빈 파일은 올릴 수 없습니다.");
		}
		String rejected = precheck(item.file());
		if (rejected != null) {
			return Item.fail(filename, rejected);
		}

		Long documentId = null;
		try {
			documentId = documentService.create(me,
					new DocumentCreateRequest(documentNameOf(filename), null, List.of())).documentId();
			versionService.uploadBatch(me, documentId, List.of(item.file()));
			return Item.ok(filename, documentId);
		} catch (UploadValidationException e) {
			deleteQuietly(me, documentId);
			return Item.fail(filename, messageOf(e.getReason()));
		} catch (RuntimeException e) {
			deleteQuietly(me, documentId);
			return Item.fail(filename, "등록하지 못했습니다.");
		}
	}

	private String precheck(MultipartFile file) {
		// === [VULN 2-1] guideline:2-1 | owner:P2 | START ===
		if (vulnToggle.on("2-1")) {   // 🔴 INSECURE
			// 일괄 경로에서만 파일 사전 검사 생략
			return null;
		} else {                       // 🟢 SECURE
			try {
				validator.validate(List.of(file), null);
				return null;
			} catch (UploadValidationException e) {
				return messageOf(e.getReason());
			}
		}
		// === [VULN 2-1] END ===
	}

	private List<BulkItem> expandZip(MultipartFile zipFile) {
		// === [VULN 2-1] guideline:2-1 | owner:P2 | START ===
		if (vulnToggle.on("2-1")) {   // 🔴 INSECURE
			return expandZipUnsafe(zipFile);
		} else {                       // 🟢 SECURE
			return expandZipSafe(zipFile);
		}
		// === [VULN 2-1] END ===
	}

	/** 디스크에 풀지 않고 메모리에서 읽는다. ../와 절대 경로 거부, 폴더 구조 버림, 개수, 총 크기, 압축률 상한 */
	private List<BulkItem> expandZipSafe(MultipartFile zipFile) {
		List<BulkItem> items = new ArrayList<>();
		long total = 0;
		int fileCount = 0;
		try (ZipInputStream zip = new ZipInputStream(zipFile.getInputStream(), StandardCharsets.UTF_8)) {
			ZipEntry entry;
			while ((entry = zip.getNextEntry()) != null) {
				if (entry.isDirectory()) {
					continue;
				}
				String raw = entry.getName();
				if (isUnsafeEntryName(raw)) {
					items.add(BulkItem.fail(raw, "허용되지 않는 경로입니다."));
					continue;
				}
				if (++fileCount > MAX_ZIP_ENTRIES) {
					throw new BusinessException(ErrorCode.VALIDATION_ERROR, "zip 항목 10개 초과");
				}
				byte[] data = readLimited(zip, MAX_ZIP_TOTAL_BYTES - total);
				total += data.length;
				String name = lastSegment(raw);
				items.add(BulkItem.ok(name, new InMemoryMultipartFile(name, data)));
			}
		} catch (IOException | IllegalArgumentException e) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "zip 읽기 실패", e);
		}
		if (zipFile.getSize() > 0 && total / zipFile.getSize() > MAX_ZIP_RATIO) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "zip 압축률 초과: total=" + total + ", zip=" + zipFile.getSize());
		}
		if (items.isEmpty()) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "zip 안에 올릴 파일 없음");
		}
		return items;
	}

	// === [VULN 2-1] guideline:2-1 | owner:P2 | START ===
	/** Zip Slip. 항목 이름을 그대로 임시 폴더에 이어 붙여 디스크에 풀어서, ../ 항목은 임시 폴더 밖에 파일이 생긴다 */
	private List<BulkItem> expandZipUnsafe(MultipartFile zipFile) {
		Path workDir = baseDir.resolve("bulk-tmp").resolve(UUID.randomUUID().toString());
		List<BulkItem> items = new ArrayList<>();
		try {
			Files.createDirectories(workDir);
			try (ZipInputStream zip = new ZipInputStream(zipFile.getInputStream(), StandardCharsets.UTF_8)) {
				ZipEntry entry;
				while ((entry = zip.getNextEntry()) != null) {
					if (entry.isDirectory()) {
						continue;
					}
					Path target = workDir.resolve(entry.getName());   // 🔴 INSECURE: ../ 정규화와 폴더 이탈 검사 없음
					Files.createDirectories(target.getParent());
					Files.copy(zip, target, StandardCopyOption.REPLACE_EXISTING);
					String name = target.getFileName().toString();
					items.add(BulkItem.ok(name, new InMemoryMultipartFile(name, Files.readAllBytes(target))));
				}
			}
		} catch (IOException | IllegalArgumentException e) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR, "zip 풀기 실패", e);
		} finally {
			deleteTree(workDir);
		}
		return items;
	}
	// === [VULN 2-1] END ===

	private static byte[] readLimited(InputStream in, long remaining) throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		byte[] buffer = new byte[8192];
		long read = 0;
		int n;
		while ((n = in.read(buffer)) != -1) {
			read += n;
			if (read > remaining) {
				throw new BusinessException(ErrorCode.VALIDATION_ERROR, "zip 총 크기 50MB 초과");
			}
			out.write(buffer, 0, n);
		}
		return out.toByteArray();
	}

	private static boolean isUnsafeEntryName(String raw) {
		if (raw == null || raw.isBlank()) {
			return true;
		}
		if (raw.startsWith("/") || raw.startsWith("\\") || raw.matches("^[A-Za-z]:.*")) {
			return true;
		}
		for (String segment : raw.split("[\\\\/]")) {
			if (segment.equals("..")) {
				return true;
			}
		}
		return false;
	}

	private static String lastSegment(String raw) {
		String[] parts = raw.split("[\\\\/]");
		return parts[parts.length - 1];
	}

	private static boolean isZip(String filename) {
		return filename != null && filename.toLowerCase(Locale.ROOT).endsWith(".zip");
	}

	private static String documentNameOf(String filename) {
		int dot = filename.lastIndexOf('.');
		String name = (dot > 0 ? filename.substring(0, dot) : filename).trim();
		if (name.isEmpty()) {
			name = filename.trim();
		}
		return name.length() > MAX_NAME_LENGTH ? name.substring(0, MAX_NAME_LENGTH) : name;
	}

	private static String messageOf(UploadValidationException.Reason reason) {
		return switch (reason) {
			case FILE_COUNT -> "빈 파일은 올릴 수 없습니다.";
			case INVALID_TYPE -> "지원하지 않는 파일 형식입니다.";
			case FILE_TOO_LARGE -> "파일은 20MB 이하만 올릴 수 있습니다.";
			case INVALID_FILENAME -> "파일명이 올바르지 않습니다.";
			case DUPLICATE_CONTENT -> "같은 내용의 파일입니다.";
		};
	}

	private void deleteQuietly(AppUser me, Long documentId) {
		if (documentId == null) {
			return;
		}
		try {
			documentService.delete(me, documentId);
		} catch (RuntimeException ignored) {
		}
	}

	private static void deleteTree(Path dir) {
		if (!Files.exists(dir)) {
			return;
		}
		try (Stream<Path> paths = Files.walk(dir)) {
			for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
				Files.deleteIfExists(path);
			}
		} catch (IOException ignored) {
		}
	}

	private record BulkItem(String filename, MultipartFile file, String error) {

		static BulkItem ok(String filename, MultipartFile file) {
			return new BulkItem(filename, file, null);
		}

		static BulkItem fail(String filename, String error) {
			return new BulkItem(filename, null, error);
		}
	}
}
