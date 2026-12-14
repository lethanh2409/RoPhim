package com.cineai.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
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

import com.cineai.catalog.dto.EpisodeRequest;
import com.cineai.catalog.dto.EpisodeResponse;
import com.cineai.catalog.dto.SkipMarkersRequest;
import com.cineai.common.exception.BadRequestException;
import com.cineai.common.exception.ConflictException;
import com.cineai.storage.StorageCleanupEvent;

@ExtendWith(MockitoExtension.class)
class EpisodeServiceTest {

    @Mock
    private EpisodeRepository episodeRepository;
    @Mock
    private MovieRepository movieRepository;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private EpisodeService episodeService;

    @Test
    void create_episode2OfSingleMovie_isRejected() {
        Movie movie = movie(MovieType.MOVIE);
        when(movieRepository.findById(1L)).thenReturn(Optional.of(movie));

        assertThatThrownBy(() -> episodeService.create(1L, new EpisodeRequest(2, null)))
                .isInstanceOf(BadRequestException.class);
        verify(episodeRepository, never()).save(any());
    }

    @Test
    void create_duplicateNumber_throwsConflict() {
        when(movieRepository.findById(1L)).thenReturn(Optional.of(movie(MovieType.SERIES)));
        when(episodeRepository.existsByMovieIdAndEpisodeNumber(1L, 3)).thenReturn(true);

        assertThatThrownBy(() -> episodeService.create(1L, new EpisodeRequest(3, "Tập 3")))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void create_trimsBlankTitleToNull() {
        when(movieRepository.findById(1L)).thenReturn(Optional.of(movie(MovieType.SERIES)));
        when(episodeRepository.save(any(Episode.class))).thenAnswer(invocation -> invocation.getArgument(0));

        EpisodeResponse response = episodeService.create(1L, new EpisodeRequest(1, "   "));

        assertThat(response.title()).isNull();
        assertThat(response.videoStatus()).isEqualTo(VideoStatus.NO_VIDEO);
    }

    @Test
    void updateSkipMarkers_valid_savesAllMarkers() {
        Episode episode = readyEpisode(1500);
        when(episodeRepository.findById(5L)).thenReturn(Optional.of(episode));

        EpisodeResponse response = episodeService.updateSkipMarkers(5L, new SkipMarkersRequest(30, 120, 1400));

        assertThat(response.skipMarkers().introStartSeconds()).isEqualTo(30);
        assertThat(response.skipMarkers().introEndSeconds()).isEqualTo(120);
        assertThat(response.skipMarkers().outroStartSeconds()).isEqualTo(1400);
    }

    @Test
    void updateSkipMarkers_introEndBeforeStart_isRejected() {
        when(episodeRepository.findById(5L)).thenReturn(Optional.of(readyEpisode(1500)));

        assertThatThrownBy(() -> episodeService.updateSkipMarkers(5L, new SkipMarkersRequest(120, 30, null)))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void updateSkipMarkers_onlyIntroStart_isRejected() {
        when(episodeRepository.findById(5L)).thenReturn(Optional.of(readyEpisode(1500)));

        assertThatThrownBy(() -> episodeService.updateSkipMarkers(5L, new SkipMarkersRequest(10, null, null)))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void updateSkipMarkers_beyondDuration_isRejected() {
        when(episodeRepository.findById(5L)).thenReturn(Optional.of(readyEpisode(600)));

        assertThatThrownBy(() -> episodeService.updateSkipMarkers(5L, new SkipMarkersRequest(0, 90, 700)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("600");
    }

    @Test
    void delete_publishesStorageCleanupForEpisodeFolder() {
        Episode episode = readyEpisode(600);
        when(episodeRepository.findById(5L)).thenReturn(Optional.of(episode));

        episodeService.delete(5L);

        verify(episodeRepository).delete(episode);
        verify(eventPublisher).publishEvent(new StorageCleanupEvent("episodes/5/"));
    }

    private static Movie movie(MovieType type) {
        Movie movie = new Movie("Phim", "phim");
        movie.setType(type);
        return movie;
    }

    private static Episode readyEpisode(int duration) {
        Episode episode = new Episode(movie(MovieType.SERIES), 1, null);
        episode.markReady("episodes/5/hls/master.m3u8", duration);
        return episode;
    }
}
