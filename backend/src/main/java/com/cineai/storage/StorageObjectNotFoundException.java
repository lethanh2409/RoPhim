package com.cineai.storage;

public class StorageObjectNotFoundException extends RuntimeException {

    public StorageObjectNotFoundException(String key) {
        super("Không tìm thấy object trong storage: " + key);
    }
}
