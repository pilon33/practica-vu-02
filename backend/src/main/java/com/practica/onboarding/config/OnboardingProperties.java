package com.practica.onboarding.config;

import java.time.ZoneId;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("onboarding")
public record OnboardingProperties(ZoneId zonaHoraria, int limiteDiario, List<String> corsOrigenes) {
}
