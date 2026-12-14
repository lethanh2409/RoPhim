package com.cineai.streaming;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.cineai.TestcontainersConfiguration;
import com.cineai.catalog.Episode;
import com.cineai.catalog.EpisodeRepository;
import com.cineai.catalog.Movie;
import com.cineai.catalog.MovieRepository;
import com.cineai.catalog.MovieType;
import com.cineai.catalog.dto.EpisodeRequest;
import com.cineai.common.security.JwtService;
import com.cineai.user.Role;
import com.cineai.user.User;
import com.cineai.user.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;

/** API tập phim, mốc bỏ qua opening, phát video và tiến độ xem, với PostgreSQL thật. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class EpisodeStreamingApiIntegrationTest {

    private static final String VIEWER = "viewer@test.local";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private MovieRepository movieRepository;
    @Autowired
    private EpisodeRepository episodeRepository;
    @Autowired
    private UserRepository userRepository;

    private Movie series;

    @BeforeEach
    void setUp() {
        series = new Movie("Bố Già", "bo-gia");
        series.setType(MovieType.SERIES);
        movieRepository.save(series);
        userRepository.save(new User(VIEWER, "{noop}x", "Viewer", Role.USER));
    }

    @Test
    void adminCreatesEpisodes_andAnyoneCanList() throws Exception {
        mockMvc.perform(post("/api/v1/movies/{id}/episodes", series.getId())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"episodeNumber\": 1}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/movies/{id}/episodes", series.getId()).header("Authorization", bearer(VIEWER, "USER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"episodeNumber\": 1}"))
                .andExpect(status().isForbidden());

        createEpisode(2, "Tập 2");
        createEpisode(1, "Tập 1");
        mockMvc.perform(post("/api/v1/movies/{id}/episodes", series.getId()).header("Authorization", admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"episodeNumber\": 1}"))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/v1/movies/{id}/episodes", series.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].episodeNumber").value(1))
                .andExpect(jsonPath("$[0].videoStatus").value("NO_VIDEO"));
    }

    @Test
    void playback_beforeVideoIsReady_returns409() throws Exception {
        long id = createEpisode(1, null);

        mockMvc.perform(get("/api/v1/episodes/{id}/playback", id))
                .andExpect(status().isConflict());
    }

    @Test
    void playback_returnsHlsUrlSkipMarkersNextEpisodeAndResumePosition() throws Exception {
        Episode first = readyEpisode(1, 1500);
        Episode second = readyEpisode(2, 1400);

        mockMvc.perform(put("/api/v1/episodes/{id}/skip-markers", first.getId()).header("Authorization", admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"introStartSeconds": 15, "introEndSeconds": 105, "outroStartSeconds": 1420}
                                """))
                .andExpect(status().isOk());

        // Khách: không có vị trí xem dở
        mockMvc.perform(get("/api/v1/episodes/{id}/playback", first.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hlsUrl").value("http://localhost:8080/media/episodes/" + first.getId()
                        + "/hls/master.m3u8"))
                .andExpect(jsonPath("$.movieTitle").value("Bố Già"))
                .andExpect(jsonPath("$.skipMarkers.introEndSeconds").value(105))
                .andExpect(jsonPath("$.nextEpisodeId").value(second.getId()))
                .andExpect(jsonPath("$.resumePositionSeconds").doesNotExist());

        // Xem tới phút 10 rồi thoát
        mockMvc.perform(put("/api/v1/episodes/{id}/progress", first.getId()).header("Authorization", viewer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"positionSeconds\": 600}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completed").value(false));

        mockMvc.perform(get("/api/v1/episodes/{id}/playback", first.getId()).header("Authorization", viewer()))
                .andExpect(jsonPath("$.resumePositionSeconds").value(600));

        mockMvc.perform(get("/api/v1/users/me/continue-watching").header("Authorization", viewer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].episodeId").value(first.getId()))
                .andExpect(jsonPath("$[0].movieSlug").value("bo-gia"))
                .andExpect(jsonPath("$[0].positionSeconds").value(600));

        // Xem tới ending -> coi như xong, biến mất khỏi "Xem tiếp", lần sau xem lại từ đầu
        mockMvc.perform(put("/api/v1/episodes/{id}/progress", first.getId()).header("Authorization", viewer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"positionSeconds\": 1430}"))
                .andExpect(jsonPath("$.completed").value(true));
        mockMvc.perform(get("/api/v1/users/me/continue-watching").header("Authorization", viewer()))
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/v1/episodes/{id}/playback", first.getId()).header("Authorization", viewer()))
                .andExpect(jsonPath("$.resumePositionSeconds").value(0));
    }

    @Test
    void saveProgress_requiresLogin() throws Exception {
        long id = createEpisode(1, null);

        mockMvc.perform(put("/api/v1/episodes/{id}/progress", id)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"positionSeconds\": 10}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/v1/episodes/{id}/progress", id).header("Authorization", viewer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"positionSeconds\": -1}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void skipMarkers_invalidRange_returns400() throws Exception {
        long id = createEpisode(1, null);

        mockMvc.perform(put("/api/v1/episodes/{id}/skip-markers", id).header("Authorization", admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"introStartSeconds\": 100, \"introEndSeconds\": 20}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void uploadVideo_rejectsNonVideoFile_andRequiresAdmin() throws Exception {
        long id = createEpisode(1, null);
        MockMultipartFile text = new MockMultipartFile("file", "notes.txt", "text/plain", "hello".getBytes());

        mockMvc.perform(multipart("/api/v1/episodes/{id}/video", id).file(text).header("Authorization", viewer()))
                .andExpect(status().isForbidden());
        mockMvc.perform(multipart("/api/v1/episodes/{id}/video", id).file(text).header("Authorization", admin()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deleteEpisode() throws Exception {
        long id = createEpisode(1, null);

        mockMvc.perform(delete("/api/v1/episodes/{id}", id).header("Authorization", admin()))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/episodes/{id}", id))
                .andExpect(status().isNotFound());
    }

    private long createEpisode(int number, String title) throws Exception {
        String body = objectMapper.writeValueAsString(new EpisodeRequest(number, title));
        String response = mockMvc.perform(post("/api/v1/movies/{id}/episodes", series.getId())
                        .header("Authorization", admin())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asLong();
    }

    private Episode readyEpisode(int number, int duration) {
        Episode episode = episodeRepository.save(new Episode(series, number, null));
        episode.markQueued("episodes/" + episode.getId() + "/source/a.mp4");
        episode.markReady("episodes/" + episode.getId() + "/hls/master.m3u8", duration);
        return episodeRepository.saveAndFlush(episode);
    }

    private String admin() {
        return bearer("admin@test.local", "ADMIN");
    }

    private String viewer() {
        return bearer(VIEWER, "USER");
    }

    private String bearer(String email, String role) {
        return "Bearer " + jwtService.generateToken(email, role);
    }
}
