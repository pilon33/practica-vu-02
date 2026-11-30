package com.practica.onboarding.support;

import java.util.concurrent.atomic.AtomicInteger;

/** Genera documentos únicos por test terminados en el dígito pedido. */
public final class Documentos {

    private static final AtomicInteger SECUENCIA = new AtomicInteger((int) (System.nanoTime() % 100_000));

    private Documentos() {
    }

    public static String terminadoEn(int ultimoDigito) {
        int base = 1_000_000 + Math.floorMod(SECUENCIA.incrementAndGet(), 8_999_999);
        return Integer.toString(base) + ultimoDigito;
    }
}
