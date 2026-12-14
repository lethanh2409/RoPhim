package com.cineai.worker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import com.cineai.TestcontainersConfiguration;
import com.cineai.catalog.Episode;
import com.cineai.catalog.EpisodeRepository;
import com.cineai.catalog.Movie;
import com.cineai.catalog.MovieRepository;
import com.cineai.catalog.VideoStatus;
import com.cineai.common.security.JwtService;

/**
 * Test end-to-end luồng thật: upload -> RabbitMQ -> worker chạy FFmpeg -> HLS trong storage -> API phát video.
 * Cần cài ffmpeg (CI cài sẵn); máy không có ffmpeg thì test tự bỏ qua.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@EnabledIf("ffmpegAvailable")
class VideoPipelineIntegrationTest {

    private static Path workDir;
    private static byte[] sampleVideo;

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private MovieRepository movieRepository;
    @Autowired
    private EpisodeRepository episodeRepository;

    @DynamicPropertySource
    static void storageProperties(DynamicPropertyRegistry registry) throws IOException {
        workDir = Files.createTempDirectory("cineai-pipeline-test");
        registry.add("app.storage.local.root-dir", () -> workDir.resolve("storage").toString());
        registry.add("app.video.work-dir", () -> workDir.resolve("work").toString());
    }

    @BeforeAll
    static void createSampleVideo() throws Exception {
        // Video 4 giây 426x240 có tiếng, nhỏ hơn mức 360p nên worker chỉ tạo 1 mức 240p
        Path sample = Files.createTempFile("sample", ".mp4");
        Process process = new ProcessBuilder("ffmpeg", "-y", "-loglevel", "error",
                "-f", "lavfi", "-i", "testsrc=size=426x240:rate=24",
                "-f", "lavfi", "-i", "sine=frequency=440",
                "-t", "4", "-c:v", "libx264", "-preset", "ultrafast", "-c:a", "aac", "-shortest",
                sample.toString())
                .inheritIO()
                .start();
        assertThat(process.waitFor()).isZero();
        sampleVideo = Files.readAllBytes(sample);
        Files.delete(sample);
    }

    @Test
    void uploadedVideo_isTranscodedToHls_andPlayable() throws Exception {
        Movie movie = movieRepository.save(new Movie("Phim test", "phim-test-" + System.nanoTime()));
        Episode episode = episodeRepository.save(new Episode(movie, 1, null));
        long id = episode.getId();

        mockMvc.perform(multipart("/api/v1/episodes/{id}/video", id)
                        .file(new MockMultipartFile("file", "sample.mp4", "video/mp4", sampleVideo))
                        .header("Authorization", "Bearer " + jwtService.generateToken("admin@test.local", "ADMIN")))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.videoStatus").value("QUEUED"));

        await().atMost(Duration.ofSeconds(60)).pollInterval(Duration.ofMillis(500)).untilAsserted(() ->
                assertThat(episodeRepository.findById(id).orElseThrow().getVideoStatus())
                        .isIn(VideoStatus.READY, VideoStatus.FAILED));

        Episode processed = episodeRepository.findById(id).orElseThrow();
        assertThat(processed.getProcessingError()).isNull();
        assertThat(processed.getVideoStatus()).isEqualTo(VideoStatus.READY);
        assertThat(processed.getDurationSeconds()).isEqualTo(4);

        mockMvc.perform(get("/api/v1/episodes/{id}/playback", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hlsUrl").value("http://localhost:8080/media/episodes/" + id + "/hls/master.m3u8"));

        // File HLS được phục vụ công khai qua /media khi dùng storage local
        String master = mockMvc.perform(get("/media/episodes/{id}/hls/master.m3u8", id))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(master).contains("RESOLUTION=426x240", "240p/index.m3u8");

        String variant = mockMvc.perform(get("/media/episodes/{id}/hls/240p/index.m3u8", id))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(variant).contains("#EXT-X-PLAYLIST-TYPE:VOD", "seg_0000.ts", "#EXT-X-ENDLIST");

        // File gốc không được public
        try (var sources = Files.list(workDir.resolve("storage/episodes/" + id + "/source"))) {
            List<Path> files = sources.toList();
            assertThat(files).hasSize(1);
            mockMvc.perform(get("/media/episodes/{id}/source/{name}", id, files.get(0).getFileName().toString()))
                    .andExpect(status().is4xxClientError());
        }
    }

    static boolean ffmpegAvailable() {
        try {
            Process process = new ProcessBuilder("ffmpeg", "-version").redirectErrorStream(true).start();
            process.getInputStream().transferTo(java.io.OutputStream.nullOutputStream());
            return process.waitFor() == 0;
        } catch (IOException | InterruptedException ex) {
            return false;
        }
    }
}
