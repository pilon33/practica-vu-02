package com.practica.onboarding.infrastructure.padron;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

class PadronHttpClientTest {

    private HttpServer server;
    private final AtomicReference<Respuesta> respuesta = new AtomicReference<>();
    private final AtomicReference<String> intentoRecibido = new AtomicReference<>();
    private PadronHttpClient client;

    @BeforeEach
    void iniciar() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/padron/verificaciones", this::responder);
        server.start();
        PadronProperties props = new PadronProperties(
                "http://127.0.0.1:" + server.getAddress().getPort() + "/padron",
                Duration.ofSeconds(1), Duration.ofMillis(500), 3, Duration.ZERO, null);
        client = new PadronHttpClient(props, RestClient.builder());
    }

    @AfterEach
    void detener() {
        server.stop(0);
    }

    @Test
    void respuestaOkDevuelveCoincidenciaYEnviaElIntento() {
        respuesta.set(new Respuesta(200, "{\"coincide\":true}", 0));

        assertThat(client.verificar("30111222", "Ana", 2)).isTrue();
        assertThat(intentoRecibido.get()).isEqualTo("2");
    }

    @Test
    void respuestaNoCoincide() {
        respuesta.set(new Respuesta(200, "{\"coincide\":false}", 0));

        assertThat(client.verificar("30111220", "Ana", 1)).isFalse();
    }

    @Test
    void error5xxEsNoDisponible() {
        respuesta.set(new Respuesta(503, "{}", 0));

        assertThatThrownBy(() -> client.verificar("30111229", "Ana", 1))
                .isInstanceOf(PadronException.NoDisponible.class);
    }

    @Test
    void error4xxEsRechazo() {
        respuesta.set(new Respuesta(400, "{}", 0));

        assertThatThrownBy(() -> client.verificar("30111222", "Ana", 1))
                .isInstanceOfSatisfying(PadronException.Rechazo.class, e -> assertThat(e.getStatus()).isEqualTo(400));
    }

    @Test
    void respuestaLentaEsTimeoutYCortaAlLlegarAlLimite() {
        respuesta.set(new Respuesta(200, "{\"coincide\":true}", 2000));

        long inicio = System.nanoTime();
        assertThatThrownBy(() -> client.verificar("30111228", "Ana", 1))
                .isInstanceOf(PadronException.Timeout.class);
        assertThat(Duration.ofNanos(System.nanoTime() - inicio)).isLessThan(Duration.ofMillis(1500));
    }

    @Test
    void sinServidorEsNoDisponible() {
        server.stop(0);

        assertThatThrownBy(() -> client.verificar("30111222", "Ana", 1))
                .isInstanceOf(PadronException.NoDisponible.class);
    }

    private void responder(HttpExchange exchange) throws IOException {
        intentoRecibido.set(exchange.getRequestHeaders().getFirst("X-Intento"));
        exchange.getRequestBody().readAllBytes();
        Respuesta r = respuesta.get();
        try {
            Thread.sleep(r.demoraMs());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        byte[] cuerpo = r.cuerpo().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        try {
            exchange.sendResponseHeaders(r.status(), cuerpo.length);
            exchange.getResponseBody().write(cuerpo);
        } catch (IOException e) {
            // el cliente ya cortó por timeout
        } finally {
            exchange.close();
        }
    }

    private record Respuesta(int status, String cuerpo, long demoraMs) {
    }
}
