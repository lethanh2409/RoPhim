package com.cineai.common.security;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Cấu hình JWT đọc từ application.yml (app.jwt.*). */
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(String secret, Duration expiration) {
}
