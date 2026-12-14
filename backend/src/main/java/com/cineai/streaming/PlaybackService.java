package com.cineai.streaming;

import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cineai.catalog.Episode;
import com.cineai.catalog.EpisodeRepository;
import com.cineai.catalog.VideoStatus;
import com.cineai.catalog.dto.EpisodeResponse.SkipMarkers;
import com.cineai.common.exception.ConflictException;
import com.cineai.common.exception.NotFoundException;
import com.cineai.storage.StorageProvider;
import com.cineai.streaming.dto.PlaybackResponse;

@Service
public class PlaybackService {

    private final EpisodeRepository episodeRepository;
    private final StorageProvider storage;
    private final WatchProgressService watchProgressService;

    public PlaybackService(EpisodeRepository episodeRepository, StorageProvider storage,
                           WatchProgressService watchProgressService) {
        this.episodeRepository = episodeRepository;
        this.storage = storage;
        this.watchProgressService = watchProgressService;
    }

    /** @param email null nếu khách chưa đăng nhập (khi đó không có vị trí xem dở). */
    @Transactional(readOnly = true)
    public PlaybackResponse getPlayback(Long episodeId, @Nullable String email) {
        Episode episode = episodeRepository.findWithMovieById(episodeId)
                .orElseThrow(() -> NotFoundException.of("Tập phim", episodeId));
        if (episode.getVideoStatus() != VideoStatus.READY) {
            throw new ConflictException("Video chưa sẵn sàng để phát (trạng thái: " + episode.getVideoStatus() + ")");
        }

        Long movieId = episode.getMovie().getId();
        Long nextEpisodeId = episodeRepository
                .findFirstByMovieIdAndEpisodeNumberGreaterThanOrderByEpisodeNumberAsc(movieId, episode.getEpisodeNumber())
                .map(Episode::getId)
                .orElse(null);
        Integer resume = email == null ? null : watchProgressService.resumePosition(email, episodeId).orElse(null);

        return new PlaybackResponse(episode.getId(), movieId, episode.getMovie().getTitle(),
                episode.getEpisodeNumber(), episode.getTitle(), storage.resolveUrl(episode.getHlsMasterKey()),
                episode.getDurationSeconds(), SkipMarkers.from(episode), nextEpisodeId, resume);
    }
}
