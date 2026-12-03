// 소유: P1 본영
package com.rookies6.DoQFlowAI.service;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 프로필 이미지 저장 < API 30, 31 > — {@code {upload-dir}/profile/{UUID}.{ext}}
 *
 * <p>문서 원본({@code {upload-dir}/{documentId}/...})과 폴더가 겹치지 않는다.
 * 저장 이름은 서버가 정하고, 읽을 때도 저장 이름만 받아 profile 폴더 밖으로 나가지 않는지 확인한다.
 */
@Component
public class ProfileImageStorage {

	private final Path baseDir;

	public ProfileImageStorage(@Value("${app.upload-dir}") String uploadDir) {
		this.baseDir = Path.of(uploadDir).toAbsolutePath().normalize().resolve("profile");
	}

	public String store(InputStream in, String extension) {
		String filename = UUID.randomUUID() + "." + extension;
		Path target = resolve(filename);
		try {
			Files.createDirectories(baseDir);
			Files.copy(in, target);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		return filename;
	}

	public byte[] read(String filename) {
		try {
			return Files.readAllBytes(resolve(filename));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	public boolean exists(String filename) {
		return Files.isRegularFile(resolve(filename));
	}

	public void deleteQuietly(String filename) {
		if (filename == null) {
			return;
		}
		try {
			Files.deleteIfExists(resolve(filename));
		} catch (IOException | IllegalArgumentException ignored) {
			// 옛 이미지 정리 실패는 본 작업을 막지 않는다
		}
	}

	private Path resolve(String filename) {
		Path target = baseDir.resolve(filename).normalize();
		if (!target.startsWith(baseDir) || !target.getParent().equals(baseDir)) {
			throw new IllegalArgumentException("invalid profile image name");
		}
		return target;
	}
}
