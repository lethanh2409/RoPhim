package com.cineai.catalog.dto;

import jakarta.validation.constraints.PositiveOrZero;

/**
 * Mốc opening / ending (giây). Gửi null để xoá mốc.
 * Phase 3 sẽ có AI tự phát hiện, admin vẫn sửa tay được qua API này.
 */
public record SkipMarkersRequest(
        @PositiveOrZero(message = "Mốc thời gian không được âm")
        Integer introStartSeconds,

        @PositiveOrZero(message = "Mốc thời gian không được âm")
        Integer introEndSeconds,

        @PositiveOrZero(message = "Mốc thời gian không được âm")
        Integer outroStartSeconds) {
}
