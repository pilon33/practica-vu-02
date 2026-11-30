package com.practica.onboarding.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import com.practica.onboarding.application.CalendarioOnboarding;
import com.practica.onboarding.domain.Solicitud;
import com.practica.onboarding.support.Documentos;
import com.practica.onboarding.support.TestcontainersConfiguration;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class SolicitudRepositoryTest {

    @Autowired
    SolicitudRepository repository;
    @Autowired
    CalendarioOnboarding calendario;

    @Test
    void elConteoDiarioUsaElDiaDeBuenosAires() {
        String doc = Documentos.terminadoEn(3);
        // 29/11 en Buenos Aires: 00:30 y 23:30 locales (03:30Z y 02:30Z del 30)
        repository.save(Solicitud.crear(doc, "Ana Pérez", Instant.parse("2026-11-29T03:30:00Z")));
        repository.save(Solicitud.crear(doc, "Ana Pérez", Instant.parse("2026-11-30T02:30:00Z")));
        // 28/11 23:59 y 30/11 00:00 en Buenos Aires: quedan afuera
        repository.save(Solicitud.crear(doc, "Ana Pérez", Instant.parse("2026-11-29T02:59:00Z")));
        repository.save(Solicitud.crear(doc, "Ana Pérez", Instant.parse("2026-11-30T03:00:00Z")));

        CalendarioOnboarding.Dia dia = calendario.diaDe(Instant.parse("2026-11-29T15:00:00Z"));

        assertThat(repository.contarCreadasEntre(doc, dia.desde(), dia.hasta())).isEqualTo(2);
    }
}
