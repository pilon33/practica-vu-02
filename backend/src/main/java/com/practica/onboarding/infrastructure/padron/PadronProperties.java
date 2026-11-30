package com.practica.onboarding.infrastructure.padron;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("padron")
public record PadronProperties(
        String baseUrl,
        Duration connectTimeout,
        Duration timeout,
        int maxIntentos,
        Duration backoff,
        Mock mock) {

    public record Mock(boolean enabled, Duration demora) {
    }
}
