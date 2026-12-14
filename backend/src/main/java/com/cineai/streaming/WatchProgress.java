package com.cineai.streaming;

import java.time.Instant;

import com.cineai.catalog.Episode;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Vị trí đang xem của một user trong một tập. Chỉ đọc qua JPA;
 * ghi bằng câu upsert trong {@link WatchProgressRepository} vì player gửi lên liên tục.
 */
@Entity
@Table(name = "watch_progress")
public class WatchProgress {

    @EmbeddedId
    private WatchProgressId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "episode_id", insertable = false, updatable = false)
    private Episode episode;

    @Column(name = "position_seconds", nullable = false)
    private int positionSeconds;

    @Column(nullable = false)
    private boolean completed;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected WatchProgress() {
    }

    public WatchProgressId getId() {
        return id;
    }

    public Episode getEpisode() {
        return episode;
    }

    public int getPositionSeconds() {
        return positionSeconds;
    }

    public boolean isCompleted() {
        return completed;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
