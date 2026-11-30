package com.practica.onboarding.domain;

public class TransicionInvalidaException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public TransicionInvalidaException(String mensaje) {
        super(mensaje);
    }
}
