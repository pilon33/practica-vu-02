package com.practica.onboarding.application.excepciones;

import java.util.UUID;

public class SolicitudNoEncontradaException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public SolicitudNoEncontradaException(UUID id) {
        super("No existe la solicitud " + id);
    }
}
