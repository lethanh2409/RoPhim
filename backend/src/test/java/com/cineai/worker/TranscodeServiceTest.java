package com.cineai.worker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.cineai.catalog.EpisodeVideoService;
import com.cineai.storage.LocalStorageProvider;

class TranscodeServiceTest {

    private static final TranscodeJob JOB = new TranscodeJob(3L, "episodes/3/source/a.mp4");

    @TempDir
    Path tempDir;

    private final EpisodeVideoService episodeVideoService = mock(EpisodeVideoService.class);
    private final FfmpegHlsTranscoder transcoder = mock(FfmpegHlsTranscoder.class);
    private LocalStorageProvider storage;
    private TranscodeService service;

    @BeforeEach
    void setUp() {
        storage = new LocalStorageProvider(tempDir.resolve("storage"), "http://cdn");
        VideoProperties properties = new VideoProperties("ffmpeg", "ffprobe", tempDir.resolve("work"), 6,
                "veryfast", Duration.ofMinutes(1), List.of());
        service = new TranscodeService(episodeVideoService, storage, transcoder, properties);
        byte[] fakeVideo = {1, 2, 3};
        storage.upload(JOB.sourceKey(), new ByteArrayInputStream(fakeVideo), fakeVideo.length, "video/mp4");
    }

    @Test
    void staleJob_isIgnored() {
        when(episodeVideoService.startProcessing(3L, JOB.sourceKey())).thenReturn(false);

        service.process(JOB);

        verifyNoInteractions(transcoder);
    }

    @Test
    void success_uploadsHlsFolder_andMarksReady() throws IOException {
        when(episodeVideoService.startProcessing(3L, JOB.sourceKey())).thenReturn(true);
        when(transcoder.transcode(any(), any())).thenAnswer(invocation -> {
            Path out = invocation.getArgument(1);
            Files.createDirectories(out.resolve("360p"));
            Files.writeString(out.resolve("master.m3u8"), "#EXTM3U");
            Files.writeString(out.resolve("360p/index.m3u8"), "#EXTM3U");
            Files.writeString(out.resolve("360p/seg_0000.ts"), "ts");
            return new HlsOutput(out, "master.m3u8", 42);
        });

        service.process(JOB);

        verify(episodeVideoService).completeProcessing(3L, "episodes/3/hls/master.m3u8", 42);
        assertThat(storage.getRootDir().resolve("episodes/3/hls/360p/seg_0000.ts")).exists();
        assertThat(tempDir.resolve("work")).isEmptyDirectory();
    }

    @Test
    void ffmpegError_marksFailed_andCleansTempFiles() {
        when(episodeVideoService.startProcessing(3L, JOB.sourceKey())).thenReturn(true);
        when(transcoder.transcode(any(), any())).thenThrow(new VideoProcessingException("ffmpeg lỗi (exit 1)"));

        service.process(JOB);

        verify(episodeVideoService).failProcessing(eq(3L), contains("ffmpeg lỗi"));
        verify(episodeVideoService, never()).completeProcessing(anyLong(), anyString(), org.mockito.ArgumentMatchers.anyInt());
        assertThat(tempDir.resolve("work")).isEmptyDirectory();
    }

    @Test
    void contentTypes_matchHlsSpec() {
        assertThat(TranscodeService.contentTypeOf(Path.of("master.m3u8"))).isEqualTo("application/vnd.apple.mpegurl");
        assertThat(TranscodeService.contentTypeOf(Path.of("seg_0001.ts"))).isEqualTo("video/mp2t");
    }
}
