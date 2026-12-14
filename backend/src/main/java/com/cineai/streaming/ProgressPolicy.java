package com.cineai.streaming;

/** Quy tắc khi nào coi là "đã xem xong" một tập. */
final class ProgressPolicy {

    /** Không có mốc ending thì xem tới 95% coi như xong (bỏ qua credit cuối). */
    static final double COMPLETED_RATIO = 0.95;

    private ProgressPolicy() {
    }

    static boolean isCompleted(int positionSeconds, Integer durationSeconds, Integer outroStartSeconds) {
        if (outroStartSeconds != null && positionSeconds >= outroStartSeconds) {
            return true;
        }
        return durationSeconds != null && durationSeconds > 0
                && positionSeconds >= durationSeconds * COMPLETED_RATIO;
    }

    /** Player có thể gửi vị trí lệch vài giây so với thời lượng thật, cắt về trong khoảng [0, duration]. */
    static int clamp(int positionSeconds, Integer durationSeconds) {
        int position = Math.max(0, positionSeconds);
        return durationSeconds != null ? Math.min(position, durationSeconds) : position;
    }
}
