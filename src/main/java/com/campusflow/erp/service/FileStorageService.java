package com.campusflow.erp.service;

import com.campusflow.erp.exception.FileStorageException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Set;
import java.util.UUID;

@Service
public class FileStorageService {

    private static final Set<String> IMAGE_EXTENSIONS = Set.of("png", "jpg", "jpeg", "webp");
    private static final Set<String> DOCUMENT_EXTENSIONS = Set.of(
            "pdf", "doc", "docx", "ppt", "pptx", "xls", "xlsx", "csv", "zip", "png", "jpg", "jpeg", "webp", "txt"
    );

    private final Path rootLocation;
    private final long maxFileSizeBytes;

    public FileStorageService(
            @Value("${app.upload.base-dir:uploads}") String baseDir,
            @Value("${app.upload.max-file-size-bytes:15728640}") long maxFileSizeBytes) {
        this.rootLocation = Paths.get(baseDir).toAbsolutePath().normalize();
        this.maxFileSizeBytes = maxFileSizeBytes;
        try {
            Files.createDirectories(this.rootLocation);
        } catch (IOException e) {
            throw new FileStorageException("Could not initialize upload directory", e);
        }
    }

    public String storeImage(MultipartFile file, String subFolder) {
        return store(file, subFolder, IMAGE_EXTENSIONS);
    }

    public String storeDocument(MultipartFile file, String subFolder) {
        return store(file, subFolder, DOCUMENT_EXTENSIONS);
    }

    private String store(MultipartFile file, String subFolder, Set<String> allowedExtensions) {
        if (file == null || file.isEmpty()) {
            throw new FileStorageException("Uploaded file is empty.");
        }
        if (file.getSize() > maxFileSizeBytes) {
            throw new FileStorageException("File exceeds maximum allowed size of " + (maxFileSizeBytes / (1024 * 1024)) + " MB.");
        }

        String originalName = StringUtils.cleanPath(file.getOriginalFilename() != null ? file.getOriginalFilename() : "file");
        if (originalName.contains("..")) {
            throw new FileStorageException("Invalid file path sequence in filename.");
        }
        String ext = getExtension(originalName);
        if (!allowedExtensions.contains(ext.toLowerCase())) {
            throw new FileStorageException("Unsupported file type '." + ext + "'. Allowed types: " + String.join(", ", allowedExtensions));
        }

        String safeFileName = UUID.randomUUID() + "." + ext.toLowerCase();
        try {
            Path targetDir = this.rootLocation.resolve(subFolder).normalize();
            if (!targetDir.startsWith(this.rootLocation)) {
                throw new FileStorageException("Invalid upload directory.");
            }
            Files.createDirectories(targetDir);
            Path targetFile = targetDir.resolve(safeFileName);
            Files.copy(file.getInputStream(), targetFile, StandardCopyOption.REPLACE_EXISTING);
            return subFolder + "/" + safeFileName;
        } catch (IOException e) {
            throw new FileStorageException("Failed to store file: " + originalName, e);
        }
    }

    public Resource loadAsResource(String relativePath) {
        try {
            Path file = this.rootLocation.resolve(relativePath).normalize();
            if (!file.startsWith(this.rootLocation)) {
                throw new FileStorageException("Invalid file path.");
            }
            Resource resource = new UrlResource(file.toUri());
            if (resource.exists() && resource.isReadable()) {
                return resource;
            }
            throw new FileStorageException("Requested file not found.");
        } catch (MalformedURLException e) {
            throw new FileStorageException("Requested file path is invalid.", e);
        }
    }

    public byte[] loadBytesIfPresent(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            return null;
        }
        try {
            Path file = this.rootLocation.resolve(relativePath).normalize();
            if (file.startsWith(this.rootLocation) && Files.isRegularFile(file) && Files.isReadable(file)) {
                return Files.readAllBytes(file);
            }
        } catch (IOException ignored) {
        }
        return null;
    }

    public void deleteQuietly(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) return;
        try {
            Path file = this.rootLocation.resolve(relativePath).normalize();
            if (file.startsWith(this.rootLocation)) {
                Files.deleteIfExists(file);
            }
        } catch (IOException ignored) {
        }
    }

    private String getExtension(String filename) {
        int idx = filename.lastIndexOf('.');
        if (idx < 0 || idx == filename.length() - 1) {
            throw new FileStorageException("File must have a valid extension.");
        }
        return filename.substring(idx + 1);
    }
}
