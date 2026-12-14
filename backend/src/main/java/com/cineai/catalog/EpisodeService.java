package com.cineai.catalog;

import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cineai.catalog.dto.EpisodeRequest;
import com.cineai.catalog.dto.EpisodeResponse;
import com.cineai.catalog.dto.SkipMarkersRequest;
import com.cineai.common.exception.BadRequestException;
import com.cineai.common.exception.ConflictException;
import com.cineai.common.exception.NotFoundException;
import com.cineai.storage.StorageCleanupEvent;
import com.cineai.storage.StorageKeys;

@Service
public class EpisodeService {

    private final EpisodeRepository episodeRepository;
    private final MovieRepository movieRepository;
    private final ApplicationEventPublisher eventPublisher;

    public EpisodeService(EpisodeRepository episodeRepository, MovieRepository movieRepository,
                          ApplicationEventPublisher eventPublisher) {
        this.episodeRepository = episodeRepository;
        this.movieRepository = movieRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public List<EpisodeResponse> listByMovie(Long movieId) {
        if (!movieRepository.existsById(movieId)) {
            throw NotFoundException.of("Phim", movieId);
        }
        return episodeRepository.findByMovieIdOrderByEpisodeNumberAsc(movieId).stream()
                .map(EpisodeResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public EpisodeResponse findById(Long id) {
        return EpisodeResponse.from(getEpisode(id));
    }

    @Transactional
    public EpisodeResponse create(Long movieId, EpisodeRequest request) {
        Movie movie = movieRepository.findById(movieId)
                .orElseThrow(() -> NotFoundException.of("Phim", movieId));
        int number = request.episodeNumber();
        if (movie.getType() == MovieType.MOVIE && number != 1) {
            throw new BadRequestException("Phim lẻ chỉ có tập số 1");
        }
        if (episodeRepository.existsByMovieIdAndEpisodeNumber(movieId, number)) {
            throw new ConflictException("Phim đã có tập " + number);
        }
        Episode episode = new Episode(movie, number, trimToNull(request.title()));
        return EpisodeResponse.from(episodeRepository.save(episode));
    }

    @Transactional
    public EpisodeResponse update(Long id, EpisodeRequest request) {
        Episode episode = getEpisode(id);
        int number = request.episodeNumber();
        if (number != episode.getEpisodeNumber()) {
            if (episode.getMovie().getType() == MovieType.MOVIE) {
                throw new BadRequestException("Phim lẻ chỉ có tập số 1");
            }
            if (episodeRepository.existsByMovieIdAndEpisodeNumber(episode.getMovie().getId(), number)) {
                throw new ConflictException("Phim đã có tập " + number);
            }
            episode.setEpisodeNumber(number);
        }
        episode.setTitle(trimToNull(request.title()));
        return EpisodeResponse.from(episode);
    }

    @Transactional
    public void delete(Long id) {
        Episode episode = getEpisode(id);
        episodeRepository.delete(episode);
        eventPublisher.publishEvent(new StorageCleanupEvent(StorageKeys.episodePrefix(id)));
    }

    @Transactional
    public EpisodeResponse updateSkipMarkers(Long id, SkipMarkersRequest request) {
        Episode episode = getEpisode(id);
        Integer introStart = request.introStartSeconds();
        Integer introEnd = request.introEndSeconds();
        Integer outroStart = request.outroStartSeconds();

        if ((introStart == null) != (introEnd == null)) {
            throw new BadRequestException("Cần nhập cả mốc bắt đầu và kết thúc opening");
        }
        if (introStart != null && introEnd <= introStart) {
            throw new BadRequestException("Mốc kết thúc opening phải sau mốc bắt đầu");
        }
        if (introEnd != null && outroStart != null && outroStart < introEnd) {
            throw new BadRequestException("Ending phải bắt đầu sau khi opening kết thúc");
        }
        Integer duration = episode.getDurationSeconds();
        if (duration != null && (exceeds(introEnd, duration) || exceeds(outroStart, duration))) {
            throw new BadRequestException("Mốc thời gian vượt quá thời lượng video (" + duration + " giây)");
        }

        episode.updateSkipMarkers(introStart, introEnd, outroStart);
        return EpisodeResponse.from(episode);
    }

    private static boolean exceeds(Integer seconds, int duration) {
        return seconds != null && seconds > duration;
    }

    private Episode getEpisode(Long id) {
        return episodeRepository.findById(id)
                .orElseThrow(() -> NotFoundException.of("Tập phim", id));
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
