package com.cineai.storage;

import java.nio.file.Path;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Cấu hình storage, chọn adapter qua app.storage.type = local | s3.
 */
@ConfigurationProperties(prefix = "app.storage")
public record StorageProperties(
        @DefaultValue("local") String type,
        @DefaultValue Local local,
        @DefaultValue S3 s3) {

    public record Local(
            @DefaultValue("./data/storage") Path rootDir,
            @DefaultValue("http://localhost:8080/media") String publicBaseUrl) {
    }

    /**
     * Dùng chung cho AWS S3, Cloudflare R2 (endpoint https://&lt;account&gt;.r2.cloudflarestorage.com, region auto)
     * và MinIO (cần pathStyleAccess = true).
     */
    public record S3(
            String endpoint,
            @DefaultValue("auto") String region,
            String bucket,
            String accessKey,
            String secretKey,
            String publicBaseUrl,
            @DefaultValue("true") boolean pathStyleAccess) {
    }
}
