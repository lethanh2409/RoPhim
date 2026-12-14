package com.cineai.worker;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.cineai.catalog.EpisodeVideoService;
import com.cineai.storage.StorageKeys;
import com.cineai.storage.StorageProvider;

/**
 * Xử lý một job: tải file gốc -> FFmpeg cắt HLS -> upload lên storage -> cập nhật trạng thái tập.
 * Không chạy trong transaction vì FFmpeg có thể mất nhiều phút.
 */
@Service
public class TranscodeService {

    private static final Logger log = LoggerFactory.getLogger(TranscodeService.class);

    private final EpisodeVideoService episodeVideoService;
    private final StorageProvider storage;
    private final FfmpegHlsTranscoder transcoder;
    private final VideoProperties properties;

    public TranscodeService(EpisodeVideoService episodeVideoService, StorageProvider storage,
                            FfmpegHlsTranscoder transcoder, VideoProperties properties) {
        this.episodeVideoService = episodeVideoService;
        this.storage = storage;
        this.transcoder = transcoder;
        this.properties = properties;
    }

    public void process(TranscodeJob job) {
        long episodeId = job.episodeId();
        if (!episodeVideoService.startProcessing(episodeId, job.sourceKey())) {
            return;
        }
        log.info("Bắt đầu cắt HLS cho tập {}", episodeId);
        long startedAt = System.nanoTime();

        Path workDir = null;
        try {
            Files.createDirectories(properties.workDir());
            workDir = Files.createTempDirectory(properties.workDir(), "episode-" + episodeId + "-");
            Path source = workDir.resolve("source");
            try (InputStream in = storage.download(job.sourceKey())) {
                Files.copy(in, source);
            }

            HlsOutput output = transcoder.transcode(source, workDir.resolve("hls"));

            String hlsPrefix = StorageKeys.episodeHlsPrefix(episodeId);
            storage.deleteByPrefix(hlsPrefix);
            uploadDirectory(output.directory(), hlsPrefix);

            episodeVideoService.completeProcessing(episodeId, hlsPrefix + output.masterPlaylist(),
                    output.durationSeconds());
            log.info("Xong tập {} trong {} giây", episodeId, (System.nanoTime() - startedAt) / 1_000_000_000);
        } catch (Exception ex) {
            log.error("Cắt HLS thất bại cho tập {}", episodeId, ex);
            episodeVideoService.failProcessing(episodeId, ex.getMessage());
        } finally {
            deleteRecursively(workDir);
        }
    }

    private void uploadDirectory(Path dir, String keyPrefix) throws IOException {
        List<Path> files;
        try (Stream<Path> walk = Files.walk(dir)) {
            files = walk.filter(Files::isRegularFile).toList();
        }
        for (Path file : files) {
            // Key luôn dùng "/" dù chạy trên Windows
            String relative = dir.relativize(file).toString().replace('\\', '/');
            storage.upload(keyPrefix + relative, file, contentTypeOf(file));
        }
    }

    static String contentTypeOf(Path file) {
        String name = file.getFileName().toString();
        if (name.endsWith(".m3u8")) {
            return "application/vnd.apple.mpegurl";
        }
        if (name.endsWith(".ts")) {
            return "video/mp2t";
        }
        return "application/octet-stream";
    }

    private static void deleteRecursively(Path dir) {
        if (dir == null || !Files.exists(dir)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.delete(path);
                } catch (IOException ex) {
                    throw new UncheckedIOException(ex);
                }
            });
        } catch (IOException | UncheckedIOException ex) {
            log.warn("Không dọn được thư mục tạm {}: {}", dir, ex.getMessage());
        }
    }
}
