package com.cineai.catalog;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

import jakarta.persistence.criteria.Join;

/**
 * Các điều kiện lọc phim, ghép lại bằng and(...). Tham số null/rỗng thì bỏ qua điều kiện đó.
 */
public final class MovieSpecifications {

    private MovieSpecifications() {
    }

    public static Specification<Movie> titleContains(String keyword) {
        return (root, query, cb) -> StringUtils.hasText(keyword)
                ? cb.like(cb.lower(root.get("title")), "%" + keyword.trim().toLowerCase() + "%")
                : null;
    }

    public static Specification<Movie> hasGenre(String genreSlug) {
        return (root, query, cb) -> {
            if (!StringUtils.hasText(genreSlug)) {
                return null;
            }
            Join<Movie, Genre> genres = root.join("genres");
            return cb.equal(genres.get("slug"), genreSlug);
        };
    }

    public static Specification<Movie> releasedIn(Integer year) {
        return (root, query, cb) -> year != null ? cb.equal(root.get("releaseYear"), year) : null;
    }

    public static Specification<Movie> hasType(MovieType type) {
        return (root, query, cb) -> type != null ? cb.equal(root.get("type"), type) : null;
    }
}
