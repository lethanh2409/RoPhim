package com.cineai.catalog;

/** Phát ra khi một tập có video gốc mới cần cắt HLS. Worker module nghe event này và đẩy job vào RabbitMQ. */
public record VideoUploadedEvent(long episodeId, String sourceKey) {
}
