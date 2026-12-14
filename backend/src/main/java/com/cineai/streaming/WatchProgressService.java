package com.cineai.streaming;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cineai.catalog.Episode;
import com.cineai.catalog.EpisodeRepository;
import com.cineai.common.exception.NotFoundException;
import com.cineai.streaming.dto.ContinueWatchingItem;
import com.cineai.streaming.dto.ProgressResponse;
import com.cineai.user.UserRepository;

@Service
public class WatchProgressService {

    static final int CONTINUE_WATCHING_LIMIT = 20;

    private final WatchProgressRepository progressRepository;
    private final EpisodeRepository episodeRepository;
    private final UserRepository userRepository;

    public WatchProgressService(WatchProgressRepository progressRepository, EpisodeRepository episodeRepository,
                                UserRepository userRepository) {
        this.progressRepository = progressRepository;
        this.episodeRepository = episodeRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public ProgressResponse save(String email, Long episodeId, int positionSeconds) {
        Long userId = getUserId(email);
        Episode episode = episodeRepository.findById(episodeId)
                .orElseThrow(() -> NotFoundException.of("Tập phim", episodeId));

        int position = ProgressPolicy.clamp(positionSeconds, episode.getDurationSeconds());
        boolean completed = ProgressPolicy.isCompleted(position, episode.getDurationSeconds(),
                episode.getOutroStartSeconds());
        progressRepository.upsert(userId, episodeId, position, completed);
        return new ProgressResponse(episodeId, position, completed);
    }

    /** Vị trí để player tua tới khi mở lại. Đã xem xong thì xem lại từ đầu. */
    @Transactional(readOnly = true)
    public Optional<Integer> resumePosition(String email, Long episodeId) {
        return userRepository.findIdByEmail(email)
                .flatMap(userId -> progressRepository.findById(new WatchProgressId(userId, episodeId)))
                .map(progress -> progress.isCompleted() ? 0 : progress.getPositionSeconds());
    }

    @Transactional(readOnly = true)
    public List<ContinueWatchingItem> continueWatching(String email) {
        return progressRepository.findInProgress(getUserId(email), PageRequest.of(0, CONTINUE_WATCHING_LIMIT))
                .stream()
                .map(ContinueWatchingItem::from)
                .toList();
    }

    private Long getUserId(String email) {
        return userRepository.findIdByEmail(email)
                .orElseThrow(() -> NotFoundException.of("Tài khoản", email));
    }
}
