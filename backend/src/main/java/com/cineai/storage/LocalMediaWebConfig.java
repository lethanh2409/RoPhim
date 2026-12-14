package com.cineai.storage;

import java.time.Duration;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Khi dùng storage local, Spring phục vụ luôn file HLS tại /media/** để player phát được ngay
 * (chỉ mở thư mục hls, file video gốc không public).
 * Trên production file được phục vụ bởi CDN (R2), không đi qua app.
 */
@Configuration
@ConditionalOnProperty(prefix = "app.storage", name = "type", havingValue = "local", matchIfMissing = true)
public class LocalMediaWebConfig implements WebMvcConfigurer {

    private final LocalStorageProvider storage;

    public LocalMediaWebConfig(LocalStorageProvider storage) {
        this.storage = storage;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/media/episodes/*/hls/**")
                .addResourceLocations(storage.getRootDir().resolve("episodes").toUri().toString())
                .setCacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePublic());
    }
}
