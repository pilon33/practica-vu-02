package com.practica.onboarding.api;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import org.springframework.data.domain.Page;

import com.practica.onboarding.api.generated.model.DecisionManual;
import com.practica.onboarding.api.generated.model.EstadoSolicitud;
import com.practica.onboarding.api.generated.model.HistorialEstado;
import com.practica.onboarding.api.generated.model.PaginaSolicitudes;
import com.practica.onboarding.api.generated.model.Solicitud;
import com.practica.onboarding.api.generated.model.SolicitudResumen;

final class SolicitudMapper {

    private SolicitudMapper() {
    }

    static Solicitud aDto(com.practica.onboarding.domain.Solicitud solicitud) {
        return new Solicitud(
                solicitud.getId(),
                solicitud.getNumeroDocumento(),
                solicitud.getNombreCompleto(),
                aDto(solicitud.getEstado()),
                fecha(solicitud.getFechaCreacion()),
                fecha(solicitud.getFechaActualizacion()),
                solicitud.getHistorial().stream().map(SolicitudMapper::aDto).toList());
    }

    static PaginaSolicitudes aDto(Page<com.practica.onboarding.domain.Solicitud> pagina) {
        return new PaginaSolicitudes(
                pagina.getContent().stream().map(SolicitudMapper::aResumen).toList(),
                pagina.getNumber(),
                pagina.getSize(),
                pagina.getTotalElements(),
                pagina.getTotalPages());
    }

    static com.practica.onboarding.domain.EstadoSolicitud aDominio(EstadoSolicitud estado) {
        return estado == null ? null : com.practica.onboarding.domain.EstadoSolicitud.valueOf(estado.name());
    }

    static com.practica.onboarding.domain.EstadoSolicitud aDominio(DecisionManual decision) {
        return com.practica.onboarding.domain.EstadoSolicitud.valueOf(decision.name());
    }

    private static SolicitudResumen aResumen(com.practica.onboarding.domain.Solicitud solicitud) {
        return new SolicitudResumen(
                solicitud.getId(),
                solicitud.getNumeroDocumento(),
                solicitud.getNombreCompleto(),
                aDto(solicitud.getEstado()),
                fecha(solicitud.getFechaCreacion()),
                fecha(solicitud.getFechaActualizacion()));
    }

    private static HistorialEstado aDto(com.practica.onboarding.domain.HistorialEstado historial) {
        return new HistorialEstado(fecha(historial.getFecha()), aDto(historial.getEstadoNuevo()), historial.getMotivo())
                .estadoAnterior(historial.getEstadoAnterior() == null ? null : aDto(historial.getEstadoAnterior()));
    }

    private static EstadoSolicitud aDto(com.practica.onboarding.domain.EstadoSolicitud estado) {
        return EstadoSolicitud.valueOf(estado.name());
    }

    private static OffsetDateTime fecha(Instant instante) {
        return instante.atOffset(ZoneOffset.UTC);
    }
}
