package com.cineai.streaming.dto;

import java.time.Instant;

import com.cineai.catalog.Episode;
import com.cineai.catalog.Movie;
import com.cineai.streaming.WatchProgress;

/** Một dòng trong mục "Xem tiếp" ở trang chủ. */
public record ContinueWatchingItem(
        Long movieId,
        String movieTitle,
        String movieSlug,
        String posterUrl,
        Long episodeId,
        int episodeNumber,
        String episodeTitle,
        int positionSeconds,
        Integer durationSeconds,
        Instant updatedAt) {

    public static ContinueWatchingItem from(WatchProgress progress) {
        Episode episode = progress.getEpisode();
        Movie movie = episode.getMovie();
        return new ContinueWatchingItem(movie.getId(), movie.getTitle(), movie.getSlug(), movie.getPosterUrl(),
                episode.getId(), episode.getEpisodeNumber(), episode.getTitle(), progress.getPositionSeconds(),
                episode.getDurationSeconds(), progress.getUpdatedAt());
    }
}
