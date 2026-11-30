package com.practica.onboarding.application;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import org.springframework.stereotype.Component;

import com.practica.onboarding.config.OnboardingProperties;

@Component
public class CalendarioOnboarding {

    private final Clock clock;
    private final ZoneId zona;

    public CalendarioOnboarding(Clock clock, OnboardingProperties properties) {
        this.clock = clock;
        this.zona = properties.zonaHoraria();
    }

    public Instant ahora() {
        return clock.instant();
    }

    public Dia diaDe(Instant instante) {
        LocalDate fecha = instante.atZone(zona).toLocalDate();
        return new Dia(fecha.atStartOfDay(zona).toInstant(), fecha.plusDays(1).atStartOfDay(zona).toInstant());
    }

    /** Intervalo [desde, hasta) del día calendario en la zona configurada. */
    public record Dia(Instant desde, Instant hasta) {
    }
}
