package com.cineai.streaming.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record ProgressRequest(
        @NotNull(message = "Thiếu vị trí đang xem")
        @PositiveOrZero(message = "Vị trí không được âm")
        Integer positionSeconds) {
}
