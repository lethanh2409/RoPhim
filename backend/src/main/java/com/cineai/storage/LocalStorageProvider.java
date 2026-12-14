package com.cineai.storage;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.stream.Stream;

/**
 * Lưu file trên ổ đĩa, dùng khi chạy local. File được phục vụ qua /media/** (xem {@link LocalMediaWebConfig}).
 */
public class LocalStorageProvider implements StorageProvider {

    private final Path rootDir;
    private final String publicBaseUrl;

    public LocalStorageProvider(Path rootDir, String publicBaseUrl) {
        this.rootDir = rootDir.toAbsolutePath().normalize();
        this.publicBaseUrl = trimTrailingSlash(publicBaseUrl);
    }

    @Override
    public void upload(String key, InputStream content, long size, String contentType) {
        Path target = resolvePath(key);
        try {
            Files.createDirectories(target.getParent());
            // Ghi ra file tạm rồi đổi tên để người đọc không thấy file ghi dở
            Path temp = Files.createTempFile(target.getParent(), ".upload-", ".tmp");
            try {
                Files.copy(content, temp, StandardCopyOption.REPLACE_EXISTING);
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (IOException ex) {
            throw new UncheckedIOException("Không ghi được " + key, ex);
        }
    }

    @Override
    public InputStream download(String key) {
        try {
            return Files.newInputStream(resolvePath(key));
        } catch (NoSuchFileException ex) {
            throw new StorageObjectNotFoundException(key);
        } catch (IOException ex) {
            throw new UncheckedIOException("Không đọc được " + key, ex);
        }
    }

    @Override
    public String resolveUrl(String key) {
        StorageKeys.validate(key);
        return publicBaseUrl + "/" + key;
    }

    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(resolvePath(key));
        } catch (IOException ex) {
            throw new UncheckedIOException("Không xoá được " + key, ex);
        }
    }

    @Override
    public void deleteByPrefix(String prefix) {
        Path dir = resolvePath(prefix);
        if (!Files.exists(dir)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(dir)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(path);
            }
        } catch (IOException ex) {
            throw new UncheckedIOException("Không xoá được " + prefix, ex);
        }
    }

    public Path getRootDir() {
        return rootDir;
    }

    private Path resolvePath(String key) {
        StorageKeys.validate(key);
        Path path = rootDir.resolve(key).normalize();
        if (!path.startsWith(rootDir)) {
            throw new IllegalArgumentException("Storage key không hợp lệ: " + key);
        }
        return path;
    }

    private static String trimTrailingSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
