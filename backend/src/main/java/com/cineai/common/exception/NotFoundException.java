package com.cineai.common.exception;

/** Ném ra khi không tìm thấy tài nguyên, được map thành HTTP 404. */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }

    public static NotFoundException of(String resource, Object id) {
        return new NotFoundException(resource + " không tồn tại: " + id);
    }
}
