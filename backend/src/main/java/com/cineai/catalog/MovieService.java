package com.cineai.catalog;

import static com.cineai.catalog.MovieSpecifications.hasGenre;
import static com.cineai.catalog.MovieSpecifications.hasType;
import static com.cineai.catalog.MovieSpecifications.releasedIn;
import static com.cineai.catalog.MovieSpecifications.titleContains;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cineai.catalog.dto.MovieRequest;
import com.cineai.catalog.dto.MovieResponse;
import com.cineai.catalog.dto.MovieSearchCriteria;
import com.cineai.common.exception.NotFoundException;
import com.cineai.common.web.PageResponse;
import com.cineai.common.web.SlugUtils;

@Service
public class MovieService {

    private final MovieRepository movieRepository;
    private final GenreRepository genreRepository;

    public MovieService(MovieRepository movieRepository, GenreRepository genreRepository) {
        this.movieRepository = movieRepository;
        this.genreRepository = genreRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<MovieResponse> search(MovieSearchCriteria criteria, Pageable pageable) {
        Specification<Movie> spec = Specification.allOf(
                titleContains(criteria.keyword()),
                hasGenre(criteria.genre()),
                releasedIn(criteria.year()),
                hasType(criteria.type()));
        return PageResponse.from(movieRepository.findAll(spec, pageable).map(MovieResponse::from));
    }

    @Transactional(readOnly = true)
    public MovieResponse findById(Long id) {
        return MovieResponse.from(getMovie(id));
    }

    @Transactional(readOnly = true)
    public MovieResponse findBySlug(String slug) {
        return movieRepository.findBySlug(slug)
                .map(MovieResponse::from)
                .orElseThrow(() -> NotFoundException.of("Phim", slug));
    }

    @Transactional
    public MovieResponse create(MovieRequest request) {
        Movie movie = new Movie(request.title().trim(), generateUniqueSlug(request.title()));
        applyRequest(movie, request);
        return MovieResponse.from(movieRepository.save(movie));
    }

    @Transactional
    public MovieResponse update(Long id, MovieRequest request) {
        Movie movie = getMovie(id);
        String newTitle = request.title().trim();
        if (!movie.getTitle().equals(newTitle)) {
            movie.setTitle(newTitle);
            movie.setSlug(generateUniqueSlug(newTitle));
        }
        applyRequest(movie, request);
        return MovieResponse.from(movie);
    }

    @Transactional
    public void delete(Long id) {
        movieRepository.delete(getMovie(id));
    }

    private void applyRequest(Movie movie, MovieRequest request) {
        movie.setDescription(request.description());
        movie.setReleaseYear(request.releaseYear());
        movie.setDurationMinutes(request.durationMinutes());
        movie.setType(request.type());
        movie.setPosterUrl(request.posterUrl());
        movie.replaceGenres(loadGenres(request.genreIds()));
    }

    private Set<Genre> loadGenres(Set<Long> genreIds) {
        if (genreIds == null || genreIds.isEmpty()) {
            return Set.of();
        }
        List<Genre> genres = genreRepository.findAllById(genreIds);
        if (genres.size() != genreIds.size()) {
            Set<Long> missing = new HashSet<>(genreIds);
            genres.forEach(genre -> missing.remove(genre.getId()));
            throw new NotFoundException("Thể loại không tồn tại: " + missing);
        }
        return new HashSet<>(genres);
    }

    /** "Mai" -> "mai"; nếu đã có thì thử "mai-2", "mai-3"... */
    private String generateUniqueSlug(String title) {
        String base = SlugUtils.toSlug(title);
        if (base.isEmpty()) {
            base = "phim";
        }
        String slug = base;
        int suffix = 2;
        while (movieRepository.existsBySlug(slug)) {
            slug = base + "-" + suffix++;
        }
        return slug;
    }

    private Movie getMovie(Long id) {
        return movieRepository.findById(id)
                .orElseThrow(() -> NotFoundException.of("Phim", id));
    }
}
