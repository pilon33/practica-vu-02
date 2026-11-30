package com.practica.onboarding.domain;

import java.util.Set;

public enum EstadoSolicitud {
    PENDIENTE,
    APROBADA,
    RECHAZADA,
    REVISION_MANUAL;

    public boolean puedeTransicionarA(EstadoSolicitud nuevo) {
        return switch (this) {
            case PENDIENTE -> Set.of(APROBADA, RECHAZADA, REVISION_MANUAL).contains(nuevo);
            case REVISION_MANUAL -> Set.of(APROBADA, RECHAZADA).contains(nuevo);
            case APROBADA, RECHAZADA -> false;
        };
    }
}
