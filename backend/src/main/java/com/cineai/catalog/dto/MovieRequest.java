package com.cineai.catalog.dto;

import java.util.Set;

import com.cineai.catalog.MovieType;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Dữ liệu tạo / cập nhật phim. genreIds rỗng hoặc null nghĩa là phim chưa gắn thể loại. */
public record MovieRequest(
        @NotBlank(message = "Tên phim không được để trống")
        @Size(max = 255, message = "Tên phim tối đa 255 ký tự")
        String title,

        String description,

        @Min(value = 1888, message = "Năm phát hành không hợp lệ")
        @Max(value = 2100, message = "Năm phát hành không hợp lệ")
        Integer releaseYear,

        @Positive(message = "Thời lượng phải lớn hơn 0")
        Integer durationMinutes,

        @NotNull(message = "Loại phim không được để trống")
        MovieType type,

        @Size(max = 500, message = "URL poster tối đa 500 ký tự")
        String posterUrl,

        Set<Long> genreIds) {
}
