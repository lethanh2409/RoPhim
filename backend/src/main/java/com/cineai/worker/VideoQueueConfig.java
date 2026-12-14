package com.cineai.worker;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Khai báo exchange / queue cho job cắt HLS.
 * Message không đọc được (sai định dạng...) bị reject sẽ chuyển sang dead-letter queue để xem lại, không lặp vô hạn.
 */
@Configuration
@EnableConfigurationProperties(VideoProperties.class)
public class VideoQueueConfig {

    public static final String EXCHANGE = "cineai.video";
    public static final String TRANSCODE_QUEUE = "video.transcode";
    public static final String TRANSCODE_ROUTING_KEY = "transcode";
    public static final String DEAD_LETTER_EXCHANGE = "cineai.video.dlx";
    public static final String TRANSCODE_DEAD_LETTER_QUEUE = "video.transcode.dlq";

    @Bean
    DirectExchange videoExchange() {
        return new DirectExchange(EXCHANGE);
    }

    @Bean
    DirectExchange videoDeadLetterExchange() {
        return new DirectExchange(DEAD_LETTER_EXCHANGE);
    }

    @Bean
    Queue transcodeQueue() {
        return QueueBuilder.durable(TRANSCODE_QUEUE)
                .deadLetterExchange(DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(TRANSCODE_ROUTING_KEY)
                .build();
    }

    @Bean
    Queue transcodeDeadLetterQueue() {
        return QueueBuilder.durable(TRANSCODE_DEAD_LETTER_QUEUE).build();
    }

    @Bean
    Binding transcodeBinding() {
        return BindingBuilder.bind(transcodeQueue()).to(videoExchange()).with(TRANSCODE_ROUTING_KEY);
    }

    @Bean
    Binding transcodeDeadLetterBinding() {
        return BindingBuilder.bind(transcodeDeadLetterQueue()).to(videoDeadLetterExchange())
                .with(TRANSCODE_ROUTING_KEY);
    }

    /** Gửi / nhận message dạng JSON thay vì Java serialization. */
    @Bean
    MessageConverter jsonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}
