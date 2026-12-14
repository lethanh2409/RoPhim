package com.cineai.worker;

import java.nio.file.Path;

/** Kết quả cắt HLS: thư mục chứa master.m3u8 và các thư mục con theo chất lượng. */
public record HlsOutput(Path directory, String masterPlaylist, int durationSeconds) {
}
