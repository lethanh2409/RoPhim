package com.cineai.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;

/** Chạy adapter S3 với một S3 giả lập (Adobe S3Mock) trong Docker, cùng API với R2 / AWS S3. */
@Testcontainers
class S3StorageProviderIntegrationTest {

    private static final String BUCKET = "cineai-test";

    @Container
    static final GenericContainer<?> S3_MOCK = new GenericContainer<>("adobe/s3mock:4.7.0").withExposedPorts(9090);

    private static S3Client s3;
    private static S3StorageProvider storage;

    @BeforeAll
    static void setUp() {
        s3 = S3Client.builder()
                .endpointOverride(URI.create("http://" + S3_MOCK.getHost() + ":" + S3_MOCK.getMappedPort(9090)))
                .region(Region.of("auto"))
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create("test", "test")))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .build();
        s3.createBucket(builder -> builder.bucket(BUCKET));
        storage = new S3StorageProvider(s3, BUCKET, "https://cdn.example.com/");
    }

    @AfterAll
    static void tearDown() {
        s3.close();
    }

    @Test
    void uploadDownloadAndResolveUrl() throws Exception {
        put("episodes/1/hls/master.m3u8", "#EXTM3U");

        try (InputStream in = storage.download("episodes/1/hls/master.m3u8")) {
            assertThat(new String(in.readAllBytes(), StandardCharsets.UTF_8)).isEqualTo("#EXTM3U");
        }
        assertThat(storage.resolveUrl("episodes/1/hls/master.m3u8"))
                .isEqualTo("https://cdn.example.com/episodes/1/hls/master.m3u8");
    }

    @Test
    void deleteByPrefix_removesOnlyMatchingObjects() {
        for (int i = 0; i < 5; i++) {
            put("episodes/2/hls/360p/seg_000" + i + ".ts", "x");
        }
        put("episodes/20/hls/master.m3u8", "keep");

        storage.deleteByPrefix("episodes/2/");

        assertThat(keys("episodes/2/")).isEmpty();
        assertThat(keys("episodes/20/")).containsExactly("episodes/20/hls/master.m3u8");
    }

    @Test
    void download_missingKey_throwsNotFound() {
        assertThatThrownBy(() -> storage.download("episodes/404/none.ts"))
                .isInstanceOf(StorageObjectNotFoundException.class);
    }

    private static void put(String key, String content) {
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        storage.upload(key, new ByteArrayInputStream(bytes), bytes.length, "text/plain");
    }

    private static java.util.List<String> keys(String prefix) {
        return s3.listObjectsV2(ListObjectsV2Request.builder().bucket(BUCKET).prefix(prefix).build())
                .contents().stream().map(object -> object.key()).toList();
    }
}
