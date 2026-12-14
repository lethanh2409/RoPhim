package com.cineai.common.exception;

/** Dữ liệu hợp lệ về định dạng nhưng sai nghiệp vụ (vd: mốc opening vượt quá thời lượng), map thành HTTP 400. */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
