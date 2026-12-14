package com.cineai.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import io.jsonwebtoken.JwtException;

class JwtServiceTest {

    // Base64 của chuỗi 48 byte, chỉ dùng cho test
    private static final String SECRET = "dGVzdC1zZWNyZXQta2V5LWZvci11bml0LXRlc3RzLW9ubHktMTIzNDU2Nzg5MA==";
    private static final String OTHER_SECRET = "b3RoZXItc2VjcmV0LWtleS1mb3ItdW5pdC10ZXN0cy1vbmx5LTEyMzQ1Njc4OQ==";

    private final JwtService jwtService = new JwtService(new JwtProperties(SECRET, Duration.ofHours(1)));

    @Test
    void generatedToken_canBeParsedBack() {
        String token = jwtService.generateToken("thanh@example.com", "USER");

        JwtService.TokenPayload payload = jwtService.parseToken(token);

        assertThat(payload.email()).isEqualTo("thanh@example.com");
        assertThat(payload.role()).isEqualTo("USER");
    }

    @Test
    void expiredToken_isRejected() {
        JwtService expiredJwt = new JwtService(new JwtProperties(SECRET, Duration.ofSeconds(-1)));
        String token = expiredJwt.generateToken("thanh@example.com", "USER");

        assertThatThrownBy(() -> jwtService.parseToken(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void tokenSignedWithAnotherKey_isRejected() {
        JwtService otherService = new JwtService(new JwtProperties(OTHER_SECRET, Duration.ofHours(1)));
        String token = otherService.generateToken("hacker@example.com", "ADMIN");

        assertThatThrownBy(() -> jwtService.parseToken(token)).isInstanceOf(JwtException.class);
    }
}
