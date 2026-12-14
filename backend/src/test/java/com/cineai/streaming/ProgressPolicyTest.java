package com.cineai.streaming;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ProgressPolicyTest {

    @Test
    void completed_whenReachingOutro() {
        assertThat(ProgressPolicy.isCompleted(1300, 1500, 1300)).isTrue();
        assertThat(ProgressPolicy.isCompleted(1299, 1500, 1300)).isFalse();
    }

    @Test
    void completed_at95PercentWhenNoOutroMarker() {
        assertThat(ProgressPolicy.isCompleted(950, 1000, null)).isTrue();
        assertThat(ProgressPolicy.isCompleted(949, 1000, null)).isFalse();
    }

    @Test
    void notCompleted_whenDurationUnknown() {
        assertThat(ProgressPolicy.isCompleted(99999, null, null)).isFalse();
    }

    @Test
    void clamp_keepsPositionInsideVideo() {
        assertThat(ProgressPolicy.clamp(1510, 1500)).isEqualTo(1500);
        assertThat(ProgressPolicy.clamp(-3, 1500)).isZero();
        assertThat(ProgressPolicy.clamp(42, null)).isEqualTo(42);
    }
}
