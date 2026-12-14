package com.cineai.worker;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.cineai.catalog.EpisodeVideoService;
import com.cineai.catalog.VideoUploadedEvent;

/**
 * Đẩy job vào RabbitMQ SAU KHI transaction commit: nếu gửi ngay trong transaction mà DB rollback,
 * worker sẽ nhận job cho một trạng thái không tồn tại.
 */
@Component
public class TranscodeJobPublisher {

    private static final Logger log = LoggerFactory.getLogger(TranscodeJobPublisher.class);

    private final RabbitTemplate rabbitTemplate;
    private final EpisodeVideoService episodeVideoService;

    public TranscodeJobPublisher(RabbitTemplate rabbitTemplate, EpisodeVideoService episodeVideoService) {
        this.rabbitTemplate = rabbitTemplate;
        this.episodeVideoService = episodeVideoService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onVideoUploaded(VideoUploadedEvent event) {
        TranscodeJob job = new TranscodeJob(event.episodeId(), event.sourceKey());
        try {
            rabbitTemplate.convertAndSend(VideoQueueConfig.EXCHANGE, VideoQueueConfig.TRANSCODE_ROUTING_KEY, job);
            log.info("Đã gửi job cắt HLS cho tập {}", event.episodeId());
        } catch (AmqpException ex) {
            // Không để tập kẹt ở QUEUED mãi: đánh dấu lỗi để admin bấm thử lại
            log.error("Không gửi được job cho tập {}", event.episodeId(), ex);
            episodeVideoService.failProcessing(event.episodeId(), "Không gửi được job vào hàng đợi: " + ex.getMessage());
        }
    }
}
