package com.cineai.common.exception;

/** Ném ra khi dữ liệu bị trùng (email, tên thể loại...), được map thành HTTP 409. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
