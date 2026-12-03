// 소유: P2
package com.rookies6.DoQFlowAI.service;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import org.springframework.web.multipart.MultipartFile;

/** zip 안 항목을 기존 버전 업로드(UploadFileValidator, VersionService)에 그대로 넘기기 위한 메모리 파일 */
public class InMemoryMultipartFile implements MultipartFile {

	private final String originalFilename;
	private final byte[] content;

	public InMemoryMultipartFile(String originalFilename, byte[] content) {
		this.originalFilename = originalFilename;
		this.content = content == null ? new byte[0] : content;
	}

	@Override
	public String getName() {
		return "files";
	}

	@Override
	public String getOriginalFilename() {
		return originalFilename;
	}

	@Override
	public String getContentType() {
		return "application/octet-stream";
	}

	@Override
	public boolean isEmpty() {
		return content.length == 0;
	}

	@Override
	public long getSize() {
		return content.length;
	}

	@Override
	public byte[] getBytes() {
		return content.clone();
	}

	@Override
	public InputStream getInputStream() {
		return new ByteArrayInputStream(content);
	}

	@Override
	public void transferTo(File dest) throws IOException {
		Files.write(dest.toPath(), content);
	}
}
