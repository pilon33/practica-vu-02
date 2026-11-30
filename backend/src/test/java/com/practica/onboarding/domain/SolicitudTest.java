package com.practica.onboarding.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class SolicitudTest {

    private static final Instant T0 = Instant.parse("2026-11-29T12:00:00Z");
    private static final Instant T1 = T0.plusSeconds(1);

    @Test
    void seCreaEnPendienteConHistorialInicial() {
        Solicitud solicitud = Solicitud.crear("30111222", "Ana Pérez", T0);

        assertThat(solicitud.getEstado()).isEqualTo(EstadoSolicitud.PENDIENTE);
        assertThat(solicitud.getId()).isNotNull();
        assertThat(solicitud.getHistorial()).singleElement().satisfies(h -> {
            assertThat(h.getEstadoAnterior()).isNull();
            assertThat(h.getEstadoNuevo()).isEqualTo(EstadoSolicitud.PENDIENTE);
            assertThat(h.getMotivo()).isEqualTo("Solicitud creada");
            assertThat(h.getFecha()).isEqualTo(T0);
        });
    }

    @ParameterizedTest
    @EnumSource(value = EstadoSolicitud.class, names = {"APROBADA", "RECHAZADA", "REVISION_MANUAL"})
    void desdePendientePasaAEstadosDeVerificacion(EstadoSolicitud destino) {
        Solicitud solicitud = Solicitud.crear("30111222", "Ana Pérez", T0);

        solicitud.transicionarA(destino, "motivo", T1);

        assertThat(solicitud.getEstado()).isEqualTo(destino);
        assertThat(solicitud.getFechaActualizacion()).isEqualTo(T1);
        assertThat(solicitud.getHistorial()).hasSize(2).last().satisfies(h -> {
            assertThat(h.getEstadoAnterior()).isEqualTo(EstadoSolicitud.PENDIENTE);
            assertThat(h.getEstadoNuevo()).isEqualTo(destino);
            assertThat(h.getMotivo()).isEqualTo("motivo");
        });
    }

    @ParameterizedTest
    @EnumSource(value = EstadoSolicitud.class, names = {"APROBADA", "RECHAZADA"})
    void desdeRevisionManualSeResuelve(EstadoSolicitud destino) {
        Solicitud solicitud = Solicitud.crear("30111222", "Ana Pérez", T0);
        solicitud.transicionarA(EstadoSolicitud.REVISION_MANUAL, "padrón caído", T1);

        solicitud.transicionarA(destino, "operador", T1.plusSeconds(1));

        assertThat(solicitud.getEstado()).isEqualTo(destino);
        assertThat(solicitud.getHistorial()).hasSize(3);
    }

    @Test
    void noVuelveAPendiente() {
        Solicitud solicitud = Solicitud.crear("30111222", "Ana Pérez", T0);
        solicitud.transicionarA(EstadoSolicitud.REVISION_MANUAL, "padrón caído", T1);

        assertThatThrownBy(() -> solicitud.transicionarA(EstadoSolicitud.PENDIENTE, "x", T1))
                .isInstanceOf(TransicionInvalidaException.class);
        assertThatThrownBy(() -> solicitud.transicionarA(EstadoSolicitud.REVISION_MANUAL, "x", T1))
                .isInstanceOf(TransicionInvalidaException.class);
    }

    @ParameterizedTest
    @EnumSource(value = EstadoSolicitud.class, names = {"APROBADA", "RECHAZADA"})
    void unaSolicitudResueltaNoCambiaMas(EstadoSolicitud resuelta) {
        Solicitud solicitud = Solicitud.crear("30111222", "Ana Pérez", T0);
        solicitud.transicionarA(resuelta, "verificada", T1);

        for (EstadoSolicitud destino : EstadoSolicitud.values()) {
            assertThatThrownBy(() -> solicitud.transicionarA(destino, "x", T1))
                    .isInstanceOf(TransicionInvalidaException.class);
        }
        assertThat(solicitud.getEstado()).isEqualTo(resuelta);
        assertThat(solicitud.getHistorial()).hasSize(2);
    }
}
