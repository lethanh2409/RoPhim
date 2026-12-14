package com.cineai.catalog;

import java.time.Instant;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Một tập phim. Ngoài thông tin hiển thị, entity giữ trạng thái xử lý video
 * và các mốc opening / ending để player bỏ qua.
 */
@Entity
@Table(name = "episodes")
public class Episode {

    private static final int MAX_ERROR_LENGTH = 1000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "movie_id", nullable = false)
    private Movie movie;

    @Column(name = "episode_number", nullable = false)
    private int episodeNumber;

    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "video_status", nullable = false, length = 20)
    private VideoStatus videoStatus = VideoStatus.NO_VIDEO;

    @Column(name = "source_key", length = 500)
    private String sourceKey;

    @Column(name = "hls_master_key", length = 500)
    private String hlsMasterKey;

    @Column(name = "duration_seconds")
    private Integer durationSeconds;

    @Column(name = "processing_error", length = MAX_ERROR_LENGTH)
    private String processingError;

    @Column(name = "intro_start_seconds")
    private Integer introStartSeconds;

    @Column(name = "intro_end_seconds")
    private Integer introEndSeconds;

    @Column(name = "outro_start_seconds")
    private Integer outroStartSeconds;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Episode() {
    }

    public Episode(Movie movie, int episodeNumber, String title) {
        this.movie = movie;
        this.episodeNumber = episodeNumber;
        this.title = title;
    }

    /** Đã upload file gốc, chờ worker xử lý. */
    public void markQueued(String newSourceKey) {
        this.sourceKey = newSourceKey;
        this.videoStatus = VideoStatus.QUEUED;
        this.processingError = null;
    }

    public void markProcessing() {
        this.videoStatus = VideoStatus.PROCESSING;
        this.processingError = null;
    }

    public void markReady(String masterKey, int duration) {
        this.hlsMasterKey = masterKey;
        this.durationSeconds = duration;
        this.videoStatus = VideoStatus.READY;
        this.processingError = null;
    }

    public void markFailed(String error) {
        this.videoStatus = VideoStatus.FAILED;
        this.processingError = error != null && error.length() > MAX_ERROR_LENGTH
                ? error.substring(0, MAX_ERROR_LENGTH)
                : error;
    }

    public void updateSkipMarkers(Integer introStart, Integer introEnd, Integer outroStart) {
        this.introStartSeconds = introStart;
        this.introEndSeconds = introEnd;
        this.outroStartSeconds = outroStart;
    }

    public boolean isProcessing() {
        return videoStatus == VideoStatus.QUEUED || videoStatus == VideoStatus.PROCESSING;
    }

    public Long getId() {
        return id;
    }

    public Movie getMovie() {
        return movie;
    }

    public int getEpisodeNumber() {
        return episodeNumber;
    }

    public void setEpisodeNumber(int episodeNumber) {
        this.episodeNumber = episodeNumber;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public VideoStatus getVideoStatus() {
        return videoStatus;
    }

    public String getSourceKey() {
        return sourceKey;
    }

    public String getHlsMasterKey() {
        return hlsMasterKey;
    }

    public Integer getDurationSeconds() {
        return durationSeconds;
    }

    public String getProcessingError() {
        return processingError;
    }

    public Integer getIntroStartSeconds() {
        return introStartSeconds;
    }

    public Integer getIntroEndSeconds() {
        return introEndSeconds;
    }

    public Integer getOutroStartSeconds() {
        return outroStartSeconds;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
