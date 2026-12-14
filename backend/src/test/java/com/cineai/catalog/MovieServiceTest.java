package com.cineai.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.cineai.catalog.dto.MovieRequest;
import com.cineai.catalog.dto.MovieResponse;
import com.cineai.common.exception.NotFoundException;

@ExtendWith(MockitoExtension.class)
class MovieServiceTest {

    @Mock
    private MovieRepository movieRepository;
    @Mock
    private GenreRepository genreRepository;

    @InjectMocks
    private MovieService movieService;

    @Test
    void create_whenSlugAlreadyExists_appendsNumberSuffix() {
        when(movieRepository.existsBySlug("mai")).thenReturn(true);
        when(movieRepository.existsBySlug("mai-2")).thenReturn(false);
        when(movieRepository.save(any(Movie.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MovieResponse response = movieService.create(request("Mai", null));

        assertThat(response.slug()).isEqualTo("mai-2");
    }

    @Test
    void create_withUnknownGenre_throwsNotFound() {
        when(movieRepository.existsBySlug("mai")).thenReturn(false);
        when(genreRepository.findAllById(Set.of(1L, 99L))).thenReturn(List.of(new Genre("Tâm lý", "tam-ly")));

        assertThatThrownBy(() -> movieService.create(request("Mai", Set.of(1L, 99L))))
                .isInstanceOf(NotFoundException.class);
        verify(movieRepository, never()).save(any());
    }

    @Test
    void findById_whenMissing_throwsNotFound() {
        when(movieRepository.findById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> movieService.findById(42L))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("42");
    }

    private static MovieRequest request(String title, Set<Long> genreIds) {
        return new MovieRequest(title, "Mô tả", 2024, 131, MovieType.MOVIE, null, genreIds);
    }
}
