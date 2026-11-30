package com.practica.onboarding.api;

import java.net.URI;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.practica.onboarding.api.generated.SolicitudesApi;
import com.practica.onboarding.api.generated.model.EstadoSolicitud;
import com.practica.onboarding.api.generated.model.PaginaSolicitudes;
import com.practica.onboarding.api.generated.model.ResolucionManual;
import com.practica.onboarding.api.generated.model.Solicitud;
import com.practica.onboarding.api.generated.model.SolicitudCreate;
import com.practica.onboarding.application.SolicitudService;

@RestController
public class SolicitudesController implements SolicitudesApi {

    private final SolicitudService service;

    public SolicitudesController(SolicitudService service) {
        this.service = service;
    }

    @Override
    public ResponseEntity<Solicitud> crearSolicitud(SolicitudCreate solicitudCreate) {
        Solicitud creada = SolicitudMapper.aDto(
                service.crear(solicitudCreate.getNumeroDocumento(), solicitudCreate.getNombreCompleto()));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(creada.getId())
                .toUri();
        return ResponseEntity.created(location).body(creada);
    }

    @Override
    public ResponseEntity<PaginaSolicitudes> listarSolicitudes(EstadoSolicitud estado, Integer page, Integer size) {
        return ResponseEntity.ok(SolicitudMapper.aDto(service.listar(SolicitudMapper.aDominio(estado), page, size)));
    }

    @Override
    public ResponseEntity<Solicitud> obtenerSolicitud(UUID id) {
        return ResponseEntity.ok(SolicitudMapper.aDto(service.obtener(id)));
    }

    @Override
    public ResponseEntity<Solicitud> resolverSolicitud(UUID id, ResolucionManual resolucionManual) {
        return ResponseEntity.ok(SolicitudMapper.aDto(service.resolver(
                id, SolicitudMapper.aDominio(resolucionManual.getDecision()), resolucionManual.getMotivo())));
    }
}
