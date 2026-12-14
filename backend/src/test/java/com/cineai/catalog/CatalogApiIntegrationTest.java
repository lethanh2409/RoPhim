package com.cineai.catalog;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.cineai.TestcontainersConfiguration;
import com.cineai.common.security.JwtService;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class CatalogApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private GenreRepository genreRepository;

    @Test
    void listGenres_isPublic_andContainsSeedData() throws Exception {
        mockMvc.perform(get("/api/v1/genres"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].slug", hasItem("hanh-dong")));
    }

    @Test
    void createGenre_requiresAdminRole() throws Exception {
        String body = """
                {"name": "Chiến tranh"}
                """;

        mockMvc.perform(post("/api/v1/genres").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/genres").header("Authorization", bearer("USER"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/genres").header("Authorization", bearer("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value("chien-tranh"));
    }

    @Test
    void movieCrud_andSearch() throws Exception {
        Long genreId = genreRepository.findAllByOrderByNameAsc().stream()
                .filter(genre -> genre.getSlug().equals("tam-ly"))
                .findFirst().orElseThrow().getId();

        // Tạo phim
        String created = mockMvc.perform(post("/api/v1/movies").header("Authorization", bearer("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Mai", "description": "Phim của Trấn Thành", "releaseYear": 2024,
                                 "durationMinutes": 131, "type": "MOVIE", "genreIds": [%d]}
                                """.formatted(genreId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value("mai"))
                .andExpect(jsonPath("$.genres[0].slug").value("tam-ly"))
                .andReturn().getResponse().getContentAsString();
        long movieId = objectMapper.readTree(created).get("id").asLong();

        // Xem chi tiết theo slug (không cần đăng nhập)
        mockMvc.perform(get("/api/v1/movies/slug/mai"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Mai"));

        // Tìm theo từ khoá + thể loại + năm
        mockMvc.perform(get("/api/v1/movies").param("keyword", "MA").param("genre", "tam-ly").param("year", "2024"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(movieId));

        mockMvc.perform(get("/api/v1/movies").param("genre", "kinh-di"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        // Cập nhật: đổi tên thì slug đổi theo
        mockMvc.perform(put("/api/v1/movies/{id}", movieId).header("Authorization", bearer("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Mai (Bản đặc biệt)", "releaseYear": 2024, "type": "MOVIE", "genreIds": []}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slug").value("mai-ban-dac-biet"))
                .andExpect(jsonPath("$.genres").isEmpty());

        // Xoá
        mockMvc.perform(delete("/api/v1/movies/{id}", movieId).header("Authorization", bearer("ADMIN")))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/movies/{id}", movieId))
                .andExpect(status().isNotFound());
    }

    @Test
    void createMovie_withInvalidData_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/movies").header("Authorization", bearer("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "", "releaseYear": 1500}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").exists())
                .andExpect(jsonPath("$.errors.releaseYear").exists())
                .andExpect(jsonPath("$.errors.type").exists());
    }

    @Test
    void listMovies_withUnknownSortField_returns400() throws Exception {
        mockMvc.perform(get("/api/v1/movies").param("sort", "khongCo"))
                .andExpect(status().isBadRequest());
    }

    private String bearer(String role) {
        return "Bearer " + jwtService.generateToken(role.toLowerCase() + "@test.local", role);
    }
}
