package com.cineai.storage;

import java.io.InputStream;
import java.util.List;

import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.Delete;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectsRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.ObjectIdentifier;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Object;

/**
 * Adapter cho mọi storage tương thích S3: Cloudflare R2 (miễn phí băng thông ra, hợp với video),
 * AWS S3, MinIO. Player tải file qua publicBaseUrl (domain CDN / R2 public bucket).
 */
public class S3StorageProvider implements StorageProvider {

    /** Giới hạn của API DeleteObjects. */
    private static final int DELETE_BATCH_SIZE = 1000;

    private final S3Client s3;
    private final String bucket;
    private final String publicBaseUrl;

    public S3StorageProvider(S3Client s3, String bucket, String publicBaseUrl) {
        this.s3 = s3;
        this.bucket = bucket;
        this.publicBaseUrl = publicBaseUrl.endsWith("/")
                ? publicBaseUrl.substring(0, publicBaseUrl.length() - 1)
                : publicBaseUrl;
    }

    @Override
    public void upload(String key, InputStream content, long size, String contentType) {
        StorageKeys.validate(key);
        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .contentType(contentType)
                .build();
        s3.putObject(request, RequestBody.fromInputStream(content, size));
    }

    @Override
    public InputStream download(String key) {
        StorageKeys.validate(key);
        try {
            return s3.getObject(GetObjectRequest.builder().bucket(bucket).key(key).build());
        } catch (NoSuchKeyException ex) {
            throw new StorageObjectNotFoundException(key);
        }
    }

    @Override
    public String resolveUrl(String key) {
        StorageKeys.validate(key);
        return publicBaseUrl + "/" + key;
    }

    @Override
    public void delete(String key) {
        StorageKeys.validate(key);
        s3.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(key).build());
    }

    @Override
    public void deleteByPrefix(String prefix) {
        StorageKeys.validate(prefix);
        ListObjectsV2Request listRequest = ListObjectsV2Request.builder().bucket(bucket).prefix(prefix).build();
        List<ObjectIdentifier> keys = s3.listObjectsV2Paginator(listRequest).contents().stream()
                .map(S3Object::key)
                .map(key -> ObjectIdentifier.builder().key(key).build())
                .toList();

        for (int from = 0; from < keys.size(); from += DELETE_BATCH_SIZE) {
            List<ObjectIdentifier> batch = keys.subList(from, Math.min(from + DELETE_BATCH_SIZE, keys.size()));
            s3.deleteObjects(DeleteObjectsRequest.builder()
                    .bucket(bucket)
                    .delete(Delete.builder().objects(batch).quiet(true).build())
                    .build());
        }
    }
}
