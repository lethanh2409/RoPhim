package com.cineai.worker;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Cấu hình FFmpeg và các mức chất lượng HLS (app.video.*). */
@ConfigurationProperties(prefix = "app.video")
public record VideoProperties(
        @DefaultValue("ffmpeg") String ffmpegPath,
        @DefaultValue("ffprobe") String ffprobePath,
        /** Thư mục tạm để tải file gốc và ghi HLS trước khi upload. */
        Path workDir,
        /** Độ dài mỗi segment .ts (giây). */
        @DefaultValue("6") int segmentSeconds,
        @DefaultValue("veryfast") String x264Preset,
        /** Thời gian tối đa cho mỗi lần chạy FFmpeg. */
        @DefaultValue("2h") Duration processTimeout,
        List<Rendition> renditions) {

    public VideoProperties {
        if (workDir == null) {
            workDir = Path.of(System.getProperty("java.io.tmpdir"), "cineai-transcode");
        }
        if (renditions == null || renditions.isEmpty()) {
            renditions = List.of(
                    new Rendition(360, 800, 96),
                    new Rendition(720, 2800, 128),
                    new Rendition(1080, 5000, 192));
        }
    }

    /** Một mức chất lượng, vd 720p ~ 2800 kbps video + 128 kbps audio. */
    public record Rendition(int height, int videoKbps, int audioKbps) {

        public String name() {
            return height + "p";
        }

        public long bandwidthBitsPerSecond() {
            return (videoKbps + audioKbps) * 1000L;
        }
    }
}
