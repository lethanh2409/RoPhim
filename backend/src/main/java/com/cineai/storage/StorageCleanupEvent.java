package com.cineai.storage;

/**
 * Yêu cầu xoá file trong storage (một key hoặc cả một prefix).
 * Được xử lý SAU KHI transaction commit, để không mất file nếu việc xoá trong DB bị rollback.
 */
public record StorageCleanupEvent(String prefix) {
}
