package com.cineai.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import com.cineai.common.exception.ConflictException;
import com.cineai.storage.StorageCleanupEvent;

@ExtendWith(MockitoExtension.class)
class EpisodeVideoServiceTest {

    @Mock
    private EpisodeRepository episodeRepository;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private EpisodeVideoService service;

    @Test
    void attachSource_queuesEpisode_andRequestsTranscode() {
        Episode episode = episode();
        when(episodeRepository.findById(7L)).thenReturn(Optional.of(episode));

        service.attachSource(7L, "episodes/7/source/a.mp4");

        assertThat(episode.getVideoStatus()).isEqualTo(VideoStatus.QUEUED);
        verify(eventPublisher).publishEvent(new VideoUploadedEvent(7L, "episodes/7/source/a.mp4"));
    }

    @Test
    void attachSource_reupload_cleansUpOldSourceFile() {
        Episode episode = episode();
        episode.markQueued("episodes/7/source/old.mp4");
        episode.markReady("episodes/7/hls/master.m3u8", 100);
        when(episodeRepository.findById(7L)).thenReturn(Optional.of(episode));

        service.attachSource(7L, "episodes/7/source/new.mp4");

        verify(eventPublisher).publishEvent(new StorageCleanupEvent("episodes/7/source/old.mp4"));
    }

    @Test
    void attachSource_whileProcessing_throwsConflict() {
        Episode episode = episode();
        episode.markQueued("episodes/7/source/a.mp4");
        when(episodeRepository.findById(7L)).thenReturn(Optional.of(episode));

        assertThatThrownBy(() -> service.attachSource(7L, "episodes/7/source/b.mp4"))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void startProcessing_currentJob_marksProcessing() {
        Episode episode = episode();
        episode.markQueued("episodes/7/source/a.mp4");
        when(episodeRepository.findById(7L)).thenReturn(Optional.of(episode));

        assertThat(service.startProcessing(7L, "episodes/7/source/a.mp4")).isTrue();
        assertThat(episode.getVideoStatus()).isEqualTo(VideoStatus.PROCESSING);
    }

    @Test
    void startProcessing_duplicateMessage_isSkipped() {
        Episode episode = episode();
        episode.markQueued("episodes/7/source/a.mp4");
        episode.markProcessing();
        when(episodeRepository.findById(7L)).thenReturn(Optional.of(episode));

        assertThat(service.startProcessing(7L, "episodes/7/source/a.mp4")).isFalse();
    }

    @Test
    void startProcessing_jobForReplacedSource_isSkipped() {
        Episode episode = episode();
        episode.markQueued("episodes/7/source/new.mp4");
        when(episodeRepository.findById(7L)).thenReturn(Optional.of(episode));

        assertThat(service.startProcessing(7L, "episodes/7/source/old.mp4")).isFalse();
        assertThat(episode.getVideoStatus()).isEqualTo(VideoStatus.QUEUED);
    }

    @Test
    void retry_onlyAllowedAfterFailure() {
        Episode episode = episode();
        episode.markQueued("episodes/7/source/a.mp4");
        episode.markReady("episodes/7/hls/master.m3u8", 100);
        when(episodeRepository.findById(7L)).thenReturn(Optional.of(episode));

        assertThatThrownBy(() -> service.retry(7L)).isInstanceOf(ConflictException.class);
        verify(eventPublisher, never()).publishEvent(new VideoUploadedEvent(7L, "episodes/7/source/a.mp4"));
    }

    @Test
    void markFailed_truncatesLongError() {
        Episode episode = episode();
        episode.markFailed("x".repeat(5000));

        assertThat(episode.getProcessingError()).hasSize(1000);
    }

    private static Episode episode() {
        return new Episode(new Movie("Phim", "phim"), 1, null);
    }
}
