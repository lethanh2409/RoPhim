package com.cineai.catalog.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record EpisodeRequest(
        @NotNull(message = "Số tập không được để trống")
        @Positive(message = "Số tập phải lớn hơn 0")
        Integer episodeNumber,

        @Size(max = 255, message = "Tên tập tối đa 255 ký tự")
        String title) {
}
