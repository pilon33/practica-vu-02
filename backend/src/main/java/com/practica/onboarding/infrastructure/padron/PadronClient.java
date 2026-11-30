package com.practica.onboarding.infrastructure.padron;

public interface PadronClient {

    /**
     * Consulta el padrón.
     *
     * @return {@code true} si los datos coinciden
     * @throws PadronException.NoDisponible ante 5xx o error de conexión (reintentable)
     * @throws PadronException.Timeout si la respuesta supera el timeout configurado
     * @throws PadronException.Rechazo ante una respuesta 4xx
     */
    boolean verificar(String numeroDocumento, String nombreCompleto, int intento);
}
