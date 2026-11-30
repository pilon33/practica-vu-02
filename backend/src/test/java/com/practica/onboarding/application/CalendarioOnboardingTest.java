package com.practica.onboarding.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.practica.onboarding.config.OnboardingProperties;

class CalendarioOnboardingTest {

    private final CalendarioOnboarding calendario = new CalendarioOnboarding(Clock.systemUTC(),
            new OnboardingProperties(ZoneId.of("America/Argentina/Buenos_Aires"), 3, List.of()));

    @Test
    void elDiaSeCalculaEnLaZonaDeBuenosAires() {
        // 23:30 del 29/11 en Buenos Aires (UTC-3) ya es 30/11 en UTC
        CalendarioOnboarding.Dia dia = calendario.diaDe(Instant.parse("2026-11-30T02:30:00Z"));

        assertThat(dia.desde()).isEqualTo(Instant.parse("2026-11-29T03:00:00Z"));
        assertThat(dia.hasta()).isEqualTo(Instant.parse("2026-11-30T03:00:00Z"));
    }
}
