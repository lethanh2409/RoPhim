package com.cineai.catalog;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.cineai.catalog.dto.EpisodeRequest;
import com.cineai.catalog.dto.EpisodeResponse;
import com.cineai.catalog.dto.SkipMarkersRequest;

import jakarta.validation.Valid;

@RestController
public class EpisodeController {

    private final EpisodeService episodeService;

    public EpisodeController(EpisodeService episodeService) {
        this.episodeService = episodeService;
    }

    @GetMapping("/api/v1/movies/{movieId}/episodes")
    public List<EpisodeResponse> listByMovie(@PathVariable Long movieId) {
        return episodeService.listByMovie(movieId);
    }

    @PostMapping("/api/v1/movies/{movieId}/episodes")
    @ResponseStatus(HttpStatus.CREATED)
    public EpisodeResponse create(@PathVariable Long movieId, @Valid @RequestBody EpisodeRequest request) {
        return episodeService.create(movieId, request);
    }

    @GetMapping("/api/v1/episodes/{id}")
    public EpisodeResponse findById(@PathVariable Long id) {
        return episodeService.findById(id);
    }

    @PutMapping("/api/v1/episodes/{id}")
    public EpisodeResponse update(@PathVariable Long id, @Valid @RequestBody EpisodeRequest request) {
        return episodeService.update(id, request);
    }

    @DeleteMapping("/api/v1/episodes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        episodeService.delete(id);
    }

    /** Cập nhật mốc opening / ending để player hiện nút "Bỏ qua". */
    @PutMapping("/api/v1/episodes/{id}/skip-markers")
    public EpisodeResponse updateSkipMarkers(@PathVariable Long id, @Valid @RequestBody SkipMarkersRequest request) {
        return episodeService.updateSkipMarkers(id, request);
    }
}
