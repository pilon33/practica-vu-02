package com.practica.onboarding.application;

final class Documentos {

    private Documentos() {
    }

    /** Deja visibles solo los últimos 4 dígitos para no exponer el documento en logs. */
    static String enmascarar(String numeroDocumento) {
        if (numeroDocumento == null || numeroDocumento.length() <= 4) {
            return "****";
        }
        return "****" + numeroDocumento.substring(numeroDocumento.length() - 4);
    }
}
