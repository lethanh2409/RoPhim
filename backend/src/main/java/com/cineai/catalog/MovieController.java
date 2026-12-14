package com.cineai.catalog;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.cineai.catalog.dto.MovieRequest;
import com.cineai.catalog.dto.MovieResponse;
import com.cineai.catalog.dto.MovieSearchCriteria;
import com.cineai.common.web.PageResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/movies")
public class MovieController {

    private final MovieService movieService;

    public MovieController(MovieService movieService) {
        this.movieService = movieService;
    }

    /**
     * Danh sách phim có lọc và phân trang.
     * Ví dụ: GET /api/v1/movies?keyword=mai&amp;genre=tam-ly&amp;year=2024&amp;page=0&amp;size=20&amp;sort=releaseYear,desc
     */
    @GetMapping
    public PageResponse<MovieResponse> search(MovieSearchCriteria criteria,
                                              @PageableDefault(size = 20, sort = "createdAt",
                                                      direction = Sort.Direction.DESC) Pageable pageable) {
        return movieService.search(criteria, pageable);
    }

    @GetMapping("/{id}")
    public MovieResponse findById(@PathVariable Long id) {
        return movieService.findById(id);
    }

    @GetMapping("/slug/{slug}")
    public MovieResponse findBySlug(@PathVariable String slug) {
        return movieService.findBySlug(slug);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MovieResponse create(@Valid @RequestBody MovieRequest request) {
        return movieService.create(request);
    }

    @PutMapping("/{id}")
    public MovieResponse update(@PathVariable Long id, @Valid @RequestBody MovieRequest request) {
        return movieService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        movieService.delete(id);
    }
}
