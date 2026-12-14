package com.cineai.worker;

/** Message gửi qua RabbitMQ (JSON). Mang sourceKey để worker nhận ra job cũ khi admin đã upload file mới. */
public record TranscodeJob(long episodeId, String sourceKey) {
}
