package com.cineai.storage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class StorageCleanupListener {

    private static final Logger log = LoggerFactory.getLogger(StorageCleanupListener.class);

    private final StorageProvider storage;

    public StorageCleanupListener(StorageProvider storage) {
        this.storage = storage;
    }

    /** Mặc định chạy sau commit; lỗi xoá file chỉ ghi log, không ảnh hưởng request. */
    @TransactionalEventListener
    public void onCleanup(StorageCleanupEvent event) {
        try {
            storage.deleteByPrefix(event.prefix());
        } catch (RuntimeException ex) {
            log.warn("Không xoá được {} trong storage: {}", event.prefix(), ex.getMessage());
        }
    }
}
