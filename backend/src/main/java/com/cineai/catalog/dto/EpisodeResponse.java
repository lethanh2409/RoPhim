package com.cineai.catalog.dto;

import java.time.Instant;

import com.cineai.catalog.Episode;
import com.cineai.catalog.VideoStatus;

public record EpisodeResponse(
        Long id,
        Long movieId,
        int episodeNumber,
        String title,
        VideoStatus videoStatus,
        Integer durationSeconds,
        String processingError,
        SkipMarkers skipMarkers,
        Instant createdAt) {

    public record SkipMarkers(Integer introStartSeconds, Integer introEndSeconds, Integer outroStartSeconds) {

        public static SkipMarkers from(Episode episode) {
            return new SkipMarkers(episode.getIntroStartSeconds(), episode.getIntroEndSeconds(),
                    episode.getOutroStartSeconds());
        }
    }

    public static EpisodeResponse from(Episode episode) {
        return new EpisodeResponse(episode.getId(), episode.getMovie().getId(), episode.getEpisodeNumber(),
                episode.getTitle(), episode.getVideoStatus(), episode.getDurationSeconds(),
                episode.getProcessingError(), SkipMarkers.from(episode), episode.getCreatedAt());
    }
}
