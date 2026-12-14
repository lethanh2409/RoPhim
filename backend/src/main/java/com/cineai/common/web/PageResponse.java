package com.cineai.common.web;

import java.util.List;

import org.springframework.data.domain.Page;

/**
 * Định dạng JSON ổn định cho dữ liệu phân trang
 * (không trả thẳng Page của Spring vì cấu trúc của nó có thể đổi giữa các phiên bản).
 */
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages());
    }
}
