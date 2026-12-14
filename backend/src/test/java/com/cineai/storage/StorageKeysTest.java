package com.cineai.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class StorageKeysTest {

    @ParameterizedTest
    @CsvSource(nullValues = "null", value = {
            "phim.MP4, .mp4",
            "a.b.mkv, .mkv",
            "khong-duoi, ''",
            "null, ''",
            "x.<script>, ''"})
    void extensionOf_keepsOnlySafeExtension(String filename, String expected) {
        assertThat(StorageKeys.extensionOf(filename)).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {"../etc/passwd", "/abs/path", "episodes/../../x", "a\\b", " "})
    void validate_rejectsUnsafeKeys(String key) {
        assertThatThrownBy(() -> StorageKeys.validate(key)).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"episodes/1/hls/master.m3u8", "episodes/1/source/abc.mp4"})
    void validate_acceptsNormalKeys(String key) {
        StorageKeys.validate(key);
    }

    @Test
    void episodeSource_isUniquePerUpload() {
        assertThat(StorageKeys.episodeSource(1, "a.mp4"))
                .startsWith("episodes/1/source/")
                .endsWith(".mp4")
                .isNotEqualTo(StorageKeys.episodeSource(1, "a.mp4"));
    }
}
