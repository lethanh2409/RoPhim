package com.cineai.worker;

/** Thông tin video đọc bằng ffprobe. */
public record VideoInfo(double durationSeconds, int width, int height, boolean hasAudio) {
}
