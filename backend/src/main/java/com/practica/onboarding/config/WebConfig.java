package com.practica.onboarding.config;

import java.time.Clock;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.practica.onboarding.infrastructure.padron.PadronProperties;

@Configuration
@EnableConfigurationProperties({OnboardingProperties.class, PadronProperties.class})
public class WebConfig implements WebMvcConfigurer {

    private final OnboardingProperties properties;

    public WebConfig(OnboardingProperties properties) {
        this.properties = properties;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins(properties.corsOrigenes().toArray(String[]::new))
                .allowedMethods("GET", "POST")
                .exposedHeaders("Location");
    }

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
