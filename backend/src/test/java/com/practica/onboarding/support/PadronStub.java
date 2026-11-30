package com.practica.onboarding.support;

import java.util.concurrent.atomic.AtomicInteger;

import com.practica.onboarding.infrastructure.padron.PadronClient;
import com.practica.onboarding.infrastructure.padron.PadronException;

/** Reemplaza al cliente HTTP del padrón en los tests de integración; cada test define la respuesta. */
public class PadronStub implements PadronClient {

    @FunctionalInterface
    public interface Comportamiento {
        boolean responder(String numeroDocumento, int intento);
    }

    private volatile Comportamiento comportamiento = (doc, intento) -> true;
    private final AtomicInteger llamadas = new AtomicInteger();

    public void responder(Comportamiento nuevo) {
        this.comportamiento = nuevo;
        this.llamadas.set(0);
    }

    public void coincide(boolean valor) {
        responder((doc, intento) -> valor);
    }

    public void siempreNoDisponible() {
        responder((doc, intento) -> {
            throw new PadronException.NoDisponible("503", null);
        });
    }

    public void timeout() {
        responder((doc, intento) -> {
            throw new PadronException.Timeout("lento", null);
        });
    }

    public int llamadas() {
        return llamadas.get();
    }

    @Override
    public boolean verificar(String numeroDocumento, String nombreCompleto, int intento) {
        llamadas.incrementAndGet();
        return comportamiento.responder(numeroDocumento, intento);
    }
}
