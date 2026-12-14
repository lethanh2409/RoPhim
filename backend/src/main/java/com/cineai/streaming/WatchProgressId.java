package com.cineai.streaming;

import java.io.Serializable;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public record WatchProgressId(
        @Column(name = "user_id") Long userId,
        @Column(name = "episode_id") Long episodeId) implements Serializable {
}
