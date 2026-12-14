package com.cineai.catalog;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cineai.catalog.dto.GenreRequest;
import com.cineai.catalog.dto.GenreResponse;
import com.cineai.common.exception.ConflictException;
import com.cineai.common.exception.NotFoundException;
import com.cineai.common.web.SlugUtils;

@Service
public class GenreService {

    private final GenreRepository genreRepository;

    public GenreService(GenreRepository genreRepository) {
        this.genreRepository = genreRepository;
    }

    @Transactional(readOnly = true)
    public List<GenreResponse> findAll() {
        return genreRepository.findAllByOrderByNameAsc().stream()
                .map(GenreResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public GenreResponse findById(Long id) {
        return GenreResponse.from(getGenre(id));
    }

    @Transactional
    public GenreResponse create(GenreRequest request) {
        String name = request.name().trim();
        if (genreRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Thể loại đã tồn tại: " + name);
        }
        Genre genre = genreRepository.save(new Genre(name, SlugUtils.toSlug(name)));
        return GenreResponse.from(genre);
    }

    @Transactional
    public GenreResponse update(Long id, GenreRequest request) {
        Genre genre = getGenre(id);
        String name = request.name().trim();
        if (genreRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new ConflictException("Thể loại đã tồn tại: " + name);
        }
        genre.rename(name, SlugUtils.toSlug(name));
        return GenreResponse.from(genre);
    }

    @Transactional
    public void delete(Long id) {
        // Bảng movie_genres có ON DELETE CASCADE nên liên kết phim - thể loại tự bị xoá theo
        genreRepository.delete(getGenre(id));
    }

    private Genre getGenre(Long id) {
        return genreRepository.findById(id)
                .orElseThrow(() -> NotFoundException.of("Thể loại", id));
    }
}
