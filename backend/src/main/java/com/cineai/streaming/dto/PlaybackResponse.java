package com.cineai.streaming.dto;

import com.cineai.catalog.dto.EpisodeResponse.SkipMarkers;

/**
 * Mọi thứ player cần để phát một tập:
 * URL master.m3u8 cho hls.js, mốc bỏ qua opening / ending, tập kế tiếp, và vị trí xem dở (nếu đã đăng nhập).
 */
public record PlaybackResponse(
        Long episodeId,
        Long movieId,
        String movieTitle,
        int episodeNumber,
        String episodeTitle,
        String hlsUrl,
        Integer durationSeconds,
        SkipMarkers skipMarkers,
        Long nextEpisodeId,
        Integer resumePositionSeconds) {
}
