package com.cineai.worker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.cineai.worker.VideoProperties.Rendition;
import com.fasterxml.jackson.databind.ObjectMapper;

class FfmpegHlsTranscoderTest {

    private static final List<Rendition> LADDER = List.of(
            new Rendition(1080, 5000, 192), new Rendition(360, 800, 96), new Rendition(720, 2800, 128));

    private final ProcessRunner processRunner = mock(ProcessRunner.class);
    private final VideoProperties properties = new VideoProperties("ffmpeg", "ffprobe", Path.of("/tmp/w"), 6,
            "veryfast", java.time.Duration.ofMinutes(5), LADDER);
    private final FfmpegHlsTranscoder transcoder = new FfmpegHlsTranscoder(properties, processRunner, new ObjectMapper());

    @Test
    void selectRenditions_neverUpscales_andSortsAscending() {
        assertThat(FfmpegHlsTranscoder.selectRenditions(LADDER, 720))
                .extracting(Rendition::height).containsExactly(360, 720);
        assertThat(FfmpegHlsTranscoder.selectRenditions(LADDER, 2160))
                .extracting(Rendition::height).containsExactly(360, 720, 1080);
    }

    @Test
    void selectRenditions_tinySource_keepsOriginalHeight() {
        assertThat(FfmpegHlsTranscoder.selectRenditions(LADDER, 241))
                .singleElement()
                .satisfies(rendition -> {
                    assertThat(rendition.height()).isEqualTo(240);
                    assertThat(rendition.videoKbps()).isEqualTo(800);
                });
    }

    @Test
    void scaledWidth_keepsAspectRatio_andIsEven() {
        assertThat(FfmpegHlsTranscoder.scaledWidth(new VideoInfo(10, 1920, 1080, true), 720)).isEqualTo(1280);
        assertThat(FfmpegHlsTranscoder.scaledWidth(new VideoInfo(10, 1440, 1080, true), 360)).isEqualTo(480);
        assertThat(FfmpegHlsTranscoder.scaledWidth(new VideoInfo(10, 1000, 563, true), 360) % 2).isZero();
    }

    @Test
    void buildCommand_alignsKeyframesWithSegments() {
        List<String> cmd = transcoder.buildFfmpegCommand(Path.of("in.mp4"), Path.of("out/720p"),
                new Rendition(720, 2800, 128), true);

        assertThat(String.join(" ", cmd))
                .contains("-vf scale=-2:720")
                .contains("-b:v 2800k")
                .contains("-force_key_frames expr:gte(t,n_forced*6)")
                .contains("-hls_time 6")
                .contains("-hls_playlist_type vod")
                .contains("-map 0:a:0 -c:a aac -b:a 128k");
        assertThat(cmd.get(cmd.size() - 1)).endsWith("index.m3u8");
    }

    @Test
    void buildCommand_withoutAudio_skipsAudioMapping() {
        List<String> cmd = transcoder.buildFfmpegCommand(Path.of("in.mp4"), Path.of("out/360p"),
                new Rendition(360, 800, 96), false);

        assertThat(cmd).doesNotContain("0:a:0", "aac");
    }

    @Test
    void probe_parsesFfprobeJson() {
        when(processRunner.run(anyList(), any())).thenReturn("""
                {"streams":[{"codec_type":"video","width":1920,"height":1080},{"codec_type":"audio"}],
                 "format":{"duration":"1425.360000"}}
                """);

        assertThat(transcoder.probe(Path.of("in.mp4"))).isEqualTo(new VideoInfo(1425.36, 1920, 1080, true));
    }

    @Test
    void probe_fileWithoutVideo_fails() {
        when(processRunner.run(anyList(), any())).thenReturn("""
                {"streams":[{"codec_type":"audio"}],"format":{"duration":"10"}}
                """);

        assertThatThrownBy(() -> transcoder.probe(Path.of("song.mp3")))
                .isInstanceOf(VideoProcessingException.class);
    }

    @Test
    void masterPlaylist_listsEveryVariant() {
        String playlist = MasterPlaylist.build(List.of(
                new MasterPlaylist.Variant("360p/index.m3u8", 896_000, 640, 360),
                new MasterPlaylist.Variant("720p/index.m3u8", 2_928_000, 1280, 720)));

        assertThat(playlist).isEqualTo("""
                #EXTM3U
                #EXT-X-VERSION:3
                #EXT-X-STREAM-INF:BANDWIDTH=896000,RESOLUTION=640x360
                360p/index.m3u8
                #EXT-X-STREAM-INF:BANDWIDTH=2928000,RESOLUTION=1280x720
                720p/index.m3u8
                """);
    }
}
