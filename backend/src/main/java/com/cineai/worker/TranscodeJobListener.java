package com.cineai.worker;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Nhận job từ RabbitMQ. Tắt bằng app.worker.enabled=false khi muốn tách API và worker thành 2 tiến trình
 * (API không cần cài FFmpeg, worker scale riêng theo độ dài hàng đợi).
 */
@Component
@ConditionalOnProperty(prefix = "app.worker", name = "enabled", havingValue = "true", matchIfMissing = true)
public class TranscodeJobListener {

    private final TranscodeService transcodeService;

    public TranscodeJobListener(TranscodeService transcodeService) {
        this.transcodeService = transcodeService;
    }

    @RabbitListener(queues = VideoQueueConfig.TRANSCODE_QUEUE)
    public void onJob(TranscodeJob job) {
        transcodeService.process(job);
    }
}
