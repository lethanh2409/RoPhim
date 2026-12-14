package com.cineai.catalog;

/** Vòng đời video của một tập. */
public enum VideoStatus {
    /** Chưa upload video. */
    NO_VIDEO,
    /** Đã upload file gốc, đang chờ worker cắt HLS. */
    QUEUED,
    /** Worker đang chạy FFmpeg. */
    PROCESSING,
    /** Đã có HLS, phát được. */
    READY,
    /** Cắt HLS lỗi, xem processingError. */
    FAILED
}
