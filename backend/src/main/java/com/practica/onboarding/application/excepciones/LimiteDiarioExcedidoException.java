package com.practica.onboarding.application.excepciones;

public class LimiteDiarioExcedidoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public LimiteDiarioExcedidoException(int limite) {
        super("El documento ya tiene %d solicitudes hoy".formatted(limite));
    }
}
