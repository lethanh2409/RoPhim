package com.cineai.worker;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Cắt video thành HLS nhiều mức chất lượng (adaptive bitrate) bằng FFmpeg:
 * <pre>
 * hls/
 * ├── master.m3u8        &lt;- player chỉ cần URL này, tự chọn chất lượng theo băng thông
 * ├── 360p/index.m3u8, seg_0000.ts, ...
 * └── 720p/index.m3u8, seg_0000.ts, ...
 * </pre>
 * Keyframe được ép đúng mỗi {@code segmentSeconds} giây ở mọi mức chất lượng, nên các segment thẳng hàng
 * và player đổi chất lượng giữa chừng không bị giật; tua cũng chính xác tới từng segment.
 */
@Component
public class FfmpegHlsTranscoder {

    static final String MASTER_PLAYLIST = "master.m3u8";

    private final VideoProperties properties;
    private final ProcessRunner processRunner;
    private final ObjectMapper objectMapper;

    public FfmpegHlsTranscoder(VideoProperties properties, ProcessRunner processRunner, ObjectMapper objectMapper) {
        this.properties = properties;
        this.processRunner = processRunner;
        this.objectMapper = objectMapper;
    }

    public HlsOutput transcode(Path source, Path outputDir) {
        VideoInfo info = probe(source);
        List<VideoProperties.Rendition> renditions = selectRenditions(properties.renditions(), info.height());

        List<MasterPlaylist.Variant> variants = new ArrayList<>();
        for (VideoProperties.Rendition rendition : renditions) {
            Path renditionDir = createDirectories(outputDir.resolve(rendition.name()));
            processRunner.run(buildFfmpegCommand(source, renditionDir, rendition, info.hasAudio()),
                    properties.processTimeout());
            variants.add(new MasterPlaylist.Variant(rendition.name() + "/index.m3u8",
                    rendition.bandwidthBitsPerSecond(), scaledWidth(info, rendition.height()), rendition.height()));
        }

        write(outputDir.resolve(MASTER_PLAYLIST), MasterPlaylist.build(variants));
        return new HlsOutput(outputDir, MASTER_PLAYLIST, (int) Math.round(info.durationSeconds()));
    }

    VideoInfo probe(Path source) {
        String json = processRunner.run(List.of(properties.ffprobePath(), "-v", "error",
                "-show_entries", "stream=codec_type,width,height:format=duration",
                "-of", "json", source.toString()), properties.processTimeout());
        try {
            JsonNode root = objectMapper.readTree(json);
            JsonNode video = null;
            boolean hasAudio = false;
            for (JsonNode stream : root.path("streams")) {
                String type = stream.path("codec_type").asText();
                if ("video".equals(type) && video == null) {
                    video = stream;
                } else if ("audio".equals(type)) {
                    hasAudio = true;
                }
            }
            if (video == null) {
                throw new VideoProcessingException("File không có luồng video");
            }
            double duration = root.path("format").path("duration").asDouble(0);
            if (duration <= 0) {
                throw new VideoProcessingException("Không đọc được thời lượng video");
            }
            return new VideoInfo(duration, video.path("width").asInt(), video.path("height").asInt(), hasAudio);
        } catch (IOException ex) {
            throw new VideoProcessingException("Kết quả ffprobe không hợp lệ: " + ex.getMessage());
        }
    }

    /**
     * Không upscale: chỉ giữ các mức thấp hơn hoặc bằng video gốc.
     * Video gốc nhỏ hơn mọi mức (vd 240p) thì vẫn giữ mức thấp nhất, FFmpeg giữ nguyên độ phân giải gốc.
     */
    static List<VideoProperties.Rendition> selectRenditions(List<VideoProperties.Rendition> configured,
                                                            int sourceHeight) {
        List<VideoProperties.Rendition> sorted = configured.stream()
                .sorted(Comparator.comparingInt(VideoProperties.Rendition::height))
                .toList();
        List<VideoProperties.Rendition> selected = sorted.stream()
                .filter(rendition -> rendition.height() <= sourceHeight)
                .toList();
        if (!selected.isEmpty()) {
            return selected;
        }
        VideoProperties.Rendition lowest = sorted.get(0);
        return List.of(new VideoProperties.Rendition(evenDown(sourceHeight), lowest.videoKbps(), lowest.audioKbps()));
    }

    List<String> buildFfmpegCommand(Path source, Path renditionDir, VideoProperties.Rendition rendition,
                                    boolean hasAudio) {
        int segment = properties.segmentSeconds();
        List<String> cmd = new ArrayList<>(List.of(
                properties.ffmpegPath(), "-hide_banner", "-nostdin", "-y",
                "-i", source.toString(),
                "-map", "0:v:0",
                "-vf", "scale=-2:" + rendition.height(),
                "-c:v", "libx264", "-preset", properties.x264Preset(), "-profile:v", "main", "-pix_fmt", "yuv420p",
                "-b:v", rendition.videoKbps() + "k",
                "-maxrate", Math.round(rendition.videoKbps() * 1.07) + "k",
                "-bufsize", Math.round(rendition.videoKbps() * 1.5) + "k",
                "-force_key_frames", "expr:gte(t,n_forced*" + segment + ")",
                "-sc_threshold", "0"));
        if (hasAudio) {
            cmd.addAll(List.of("-map", "0:a:0", "-c:a", "aac", "-b:a", rendition.audioKbps() + "k", "-ac", "2"));
        }
        cmd.addAll(List.of(
                "-f", "hls",
                "-hls_time", String.valueOf(segment),
                "-hls_playlist_type", "vod",
                "-hls_segment_filename", renditionDir.resolve("seg_%04d.ts").toString(),
                renditionDir.resolve("index.m3u8").toString()));
        return cmd;
    }

    /** Chiều rộng sau khi scale giữ tỉ lệ, làm tròn số chẵn như "scale=-2:h" của FFmpeg. */
    static int scaledWidth(VideoInfo info, int height) {
        if (info.height() == 0) {
            return 0;
        }
        return evenDown((int) Math.round((double) info.width() * height / info.height() / 2.0) * 2);
    }

    private static int evenDown(int value) {
        return Math.max(2, value - value % 2);
    }

    private static Path createDirectories(Path dir) {
        try {
            return Files.createDirectories(dir);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private static void write(Path file, String content) {
        try {
            Files.writeString(file, content);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
