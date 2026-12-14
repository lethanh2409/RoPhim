package com.cineai.catalog.dto;

import com.cineai.catalog.MovieType;

/** Tham số lọc danh sách phim, lấy từ query string: ?keyword=&genre=&year=&type= */
public record MovieSearchCriteria(String keyword, String genre, Integer year, MovieType type) {
}
