package com.cineai.catalog.dto;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

import com.cineai.catalog.Movie;
import com.cineai.catalog.MovieType;

public record MovieResponse(
        Long id,
        String title,
        String slug,
        String description,
        Integer releaseYear,
        Integer durationMinutes,
        MovieType type,
        String posterUrl,
        List<GenreResponse> genres,
        Instant createdAt) {

    public static MovieResponse from(Movie movie) {
        List<GenreResponse> genres = movie.getGenres().stream()
                .map(GenreResponse::from)
                .sorted(Comparator.comparing(GenreResponse::name))
                .toList();
        return new MovieResponse(movie.getId(), movie.getTitle(), movie.getSlug(), movie.getDescription(),
                movie.getReleaseYear(), movie.getDurationMinutes(), movie.getType(), movie.getPosterUrl(),
                genres, movie.getCreatedAt());
    }
}
