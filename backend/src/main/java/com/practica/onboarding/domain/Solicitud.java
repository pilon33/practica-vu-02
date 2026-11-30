package com.practica.onboarding.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "solicitud")
public class Solicitud {

    static final String MOTIVO_CREACION = "Solicitud creada";

    @Id
    private UUID id;

    @Column(name = "numero_documento", nullable = false, length = 8)
    private String numeroDocumento;

    @Column(name = "nombre_completo", nullable = false, length = 120)
    private String nombreCompleto;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoSolicitud estado;

    @Column(name = "fecha_creacion", nullable = false)
    private Instant fechaCreacion;

    @Column(name = "fecha_actualizacion", nullable = false)
    private Instant fechaActualizacion;

    @Version
    private Long version;

    @OneToMany(mappedBy = "solicitud", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("fecha ASC, id ASC")
    private List<HistorialEstado> historial = new ArrayList<>();

    protected Solicitud() {
    }

    private Solicitud(String numeroDocumento, String nombreCompleto, Instant ahora) {
        this.id = UUID.randomUUID();
        this.numeroDocumento = numeroDocumento;
        this.nombreCompleto = nombreCompleto;
        this.estado = EstadoSolicitud.PENDIENTE;
        this.fechaCreacion = ahora;
        this.fechaActualizacion = ahora;
    }

    public static Solicitud crear(String numeroDocumento, String nombreCompleto, Instant ahora) {
        Solicitud solicitud = new Solicitud(numeroDocumento, nombreCompleto, ahora);
        solicitud.historial.add(
                new HistorialEstado(solicitud, ahora, null, EstadoSolicitud.PENDIENTE, MOTIVO_CREACION));
        return solicitud;
    }

    public void transicionarA(EstadoSolicitud nuevo, String motivo, Instant ahora) {
        if (!estado.puedeTransicionarA(nuevo)) {
            throw new TransicionInvalidaException(
                    "La solicitud está en %s y no puede pasar a %s".formatted(estado, nuevo));
        }
        historial.add(new HistorialEstado(this, ahora, estado, nuevo, motivo));
        this.estado = nuevo;
        this.fechaActualizacion = ahora;
    }

    public UUID getId() {
        return id;
    }

    public String getNumeroDocumento() {
        return numeroDocumento;
    }

    public String getNombreCompleto() {
        return nombreCompleto;
    }

    public EstadoSolicitud getEstado() {
        return estado;
    }

    public Instant getFechaCreacion() {
        return fechaCreacion;
    }

    public Instant getFechaActualizacion() {
        return fechaActualizacion;
    }

    public List<HistorialEstado> getHistorial() {
        return Collections.unmodifiableList(historial);
    }
}
