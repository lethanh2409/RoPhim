package com.cineai.storage;

import java.io.InputStream;

/**
 * Trừu tượng hoá nơi lưu video/segment HLS.
 * Các adapter dự kiến: LocalStorageProvider (dev), R2/S3StorageProvider, TikTokStorageProvider.
 */
public interface StorageProvider {

    /** Upload một object và trả về khoá (key) để truy xuất sau này. */
    String upload(String key, InputStream content, long size, String contentType);

    /** URL công khai hoặc signed URL để player tải về. */
    String resolveUrl(String key);

    void delete(String key);
}
