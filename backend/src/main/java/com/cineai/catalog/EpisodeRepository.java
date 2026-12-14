package com.cineai.catalog;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EpisodeRepository extends JpaRepository<Episode, Long> {

    List<Episode> findByMovieIdOrderByEpisodeNumberAsc(Long movieId);

    boolean existsByMovieIdAndEpisodeNumber(Long movieId, int episodeNumber);

    /** Tập kế tiếp để player hiện nút "Tập tiếp theo". */
    Optional<Episode> findFirstByMovieIdAndEpisodeNumberGreaterThanOrderByEpisodeNumberAsc(Long movieId,
                                                                                          int episodeNumber);

    /** Nạp kèm phim trong cùng 1 query (dùng khi cần tên phim, tránh lazy loading). */
    @EntityGraph(attributePaths = "movie")
    Optional<Episode> findWithMovieById(Long id);
}
