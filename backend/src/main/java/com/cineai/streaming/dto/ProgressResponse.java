package com.cineai.streaming.dto;

public record ProgressResponse(Long episodeId, int positionSeconds, boolean completed) {
}
