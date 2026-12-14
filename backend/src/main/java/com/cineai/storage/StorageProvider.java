package com.cineai.storage;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Trừu tượng hoá nơi lưu video gốc và file HLS (.m3u8, .ts).
 * Code nghiệp vụ chỉ biết "key" (vd: episodes/12/hls/master.m3u8), không biết file nằm ở đâu.
 * <p>
 * Adapter hiện có: {@link LocalStorageProvider} (dev), {@link S3StorageProvider} (Cloudflare R2, AWS S3, MinIO).
 */
public interface StorageProvider {

    void upload(String key, InputStream content, long size, String contentType);

    default void upload(String key, Path file, String contentType) {
        try (InputStream in = Files.newInputStream(file)) {
            upload(key, in, Files.size(file), contentType);
        } catch (IOException ex) {
            throw new UncheckedIOException("Không đọc được file " + file, ex);
        }
    }

    /** Mở stream đọc object. Người gọi phải đóng stream. */
    InputStream download(String key);

    /** URL công khai (CDN) để player tải về. */
    String resolveUrl(String key);

    void delete(String key);

    /** Xoá mọi object có key bắt đầu bằng prefix (vd: toàn bộ thư mục HLS của một tập). */
    void deleteByPrefix(String prefix);
}
