package com.cineai.catalog.dto;

import com.cineai.catalog.Genre;

public record GenreResponse(Long id, String name, String slug) {

    public static GenreResponse from(Genre genre) {
        return new GenreResponse(genre.getId(), genre.getName(), genre.getSlug());
    }
}
