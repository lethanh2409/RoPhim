package com.cineai.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalStorageProviderTest {

    @TempDir
    Path root;

    private LocalStorageProvider storage;

    @BeforeEach
    void setUp() {
        storage = new LocalStorageProvider(root, "http://localhost:8080/media/");
    }

    @Test
    void uploadThenDownload_roundTrips() throws IOException {
        put("episodes/1/hls/master.m3u8", "#EXTM3U");

        try (InputStream in = storage.download("episodes/1/hls/master.m3u8")) {
            assertThat(new String(in.readAllBytes(), StandardCharsets.UTF_8)).isEqualTo("#EXTM3U");
        }
    }

    @Test
    void resolveUrl_joinsBaseUrlWithoutDoubleSlash() {
        assertThat(storage.resolveUrl("episodes/1/hls/master.m3u8"))
                .isEqualTo("http://localhost:8080/media/episodes/1/hls/master.m3u8");
    }

    @Test
    void deleteByPrefix_removesWholeFolderOnly() {
        put("episodes/1/hls/720p/seg_0000.ts", "a");
        put("episodes/1/hls/master.m3u8", "b");
        put("episodes/2/hls/master.m3u8", "c");

        storage.deleteByPrefix("episodes/1/");

        assertThat(root.resolve("episodes/1")).doesNotExist();
        assertThat(root.resolve("episodes/2/hls/master.m3u8")).exists();
    }

    @Test
    void download_missingKey_throwsNotFound() {
        assertThatThrownBy(() -> storage.download("episodes/9/none.mp4"))
                .isInstanceOf(StorageObjectNotFoundException.class);
    }

    @Test
    void pathTraversal_isRejected() {
        assertThatThrownBy(() -> put("../outside.txt", "x")).isInstanceOf(IllegalArgumentException.class);
        assertThat(Files.exists(root.getParent().resolve("outside.txt"))).isFalse();
    }

    private void put(String key, String content) {
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        storage.upload(key, new ByteArrayInputStream(bytes), bytes.length, "text/plain");
    }
}
