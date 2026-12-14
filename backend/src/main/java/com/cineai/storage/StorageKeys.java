package com.cineai.storage;

import java.util.Locale;
import java.util.UUID;

/** Quy ước đặt key trong storage, gom về một chỗ để không rải chuỗi khắp nơi. */
public final class StorageKeys {

    private StorageKeys() {
    }

    public static String episodePrefix(long episodeId) {
        return "episodes/" + episodeId + "/";
    }

    /** Mỗi lần upload dùng tên ngẫu nhiên để không ghi đè file cũ khi worker đang đọc. */
    public static String episodeSource(long episodeId, String originalFilename) {
        return episodePrefix(episodeId) + "source/" + UUID.randomUUID() + extensionOf(originalFilename);
    }

    public static String episodeHlsPrefix(long episodeId) {
        return episodePrefix(episodeId) + "hls/";
    }

    /** Key hợp lệ: không rỗng, không bắt đầu bằng "/", không chứa ".." (tránh path traversal). */
    public static void validate(String key) {
        if (key == null || key.isBlank() || key.startsWith("/") || key.contains("..") || key.contains("\\")) {
            throw new IllegalArgumentException("Storage key không hợp lệ: " + key);
        }
    }

    static String extensionOf(String filename) {
        if (filename == null) {
            return "";
        }
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return "";
        }
        String ext = filename.substring(dot + 1).toLowerCase(Locale.ROOT);
        return ext.matches("[a-z0-9]{1,5}") ? "." + ext : "";
    }
}
