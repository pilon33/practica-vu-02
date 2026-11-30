package com.practica.onboarding.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Supplier;

import org.junit.jupiter.api.Test;

import com.practica.onboarding.application.VerificacionService.ResultadoVerificacion;
import com.practica.onboarding.domain.EstadoSolicitud;
import com.practica.onboarding.infrastructure.padron.PadronClient;
import com.practica.onboarding.infrastructure.padron.PadronException;
import com.practica.onboarding.infrastructure.padron.PadronProperties;

class VerificacionServiceTest {

    private static final PadronProperties PROPS = new PadronProperties(
            "http://padron", Duration.ofSeconds(1), Duration.ofSeconds(2), 3, Duration.ZERO, null);

    private static Supplier<Boolean> coincide(boolean valor) {
        return () -> valor;
    }

    private static Supplier<Boolean> falla(PadronException error) {
        return () -> {
            throw error;
        };
    }

    private static final PadronException NO_DISPONIBLE = new PadronException.NoDisponible("503", null);

    @Test
    void coincideApruebaEnUnIntento() {
        PadronFalso padron = new PadronFalso(coincide(true));

        ResultadoVerificacion r = new VerificacionService(padron, PROPS).verificar("30111222", "Ana");

        assertThat(r.estado()).isEqualTo(EstadoSolicitud.APROBADA);
        assertThat(r.motivo()).isEqualTo("Identidad verificada en padrón");
        assertThat(padron.intentos).containsExactly(1);
    }

    @Test
    void noCoincideRechaza() {
        PadronFalso padron = new PadronFalso(coincide(false));

        ResultadoVerificacion r = new VerificacionService(padron, PROPS).verificar("30111220", "Ana");

        assertThat(r.estado()).isEqualTo(EstadoSolicitud.RECHAZADA);
        assertThat(r.motivo()).isEqualTo("Datos no coinciden con el padrón");
    }

    @Test
    void fallaYLuegoRespondeUsaElResultadoDelReintento() {
        PadronFalso padron = new PadronFalso(falla(NO_DISPONIBLE), coincide(true));

        ResultadoVerificacion r = new VerificacionService(padron, PROPS).verificar("30111227", "Ana");

        assertThat(r.estado()).isEqualTo(EstadoSolicitud.APROBADA);
        assertThat(padron.intentos).containsExactly(1, 2);
    }

    @Test
    void tresFallasDerivanARevisionManualSinCuartaLlamada() {
        PadronFalso padron = new PadronFalso(List.of(falla(NO_DISPONIBLE), falla(NO_DISPONIBLE),
                falla(NO_DISPONIBLE), coincide(true)));

        ResultadoVerificacion r = new VerificacionService(padron, PROPS).verificar("30111229", "Ana");

        assertThat(r.estado()).isEqualTo(EstadoSolicitud.REVISION_MANUAL);
        assertThat(r.motivo()).isEqualTo("Padrón no disponible tras 3 intentos");
        assertThat(padron.intentos).containsExactly(1, 2, 3);
    }

    @Test
    void timeoutDerivaARevisionManualSinReintentar() {
        PadronFalso padron = new PadronFalso(falla(new PadronException.Timeout("lento", null)), coincide(true));

        ResultadoVerificacion r = new VerificacionService(padron, PROPS).verificar("30111228", "Ana");

        assertThat(r.estado()).isEqualTo(EstadoSolicitud.REVISION_MANUAL);
        assertThat(r.motivo()).isEqualTo("Padrón excedió el tiempo de respuesta (2s)");
        assertThat(padron.intentos).containsExactly(1);
    }

    @Test
    void respuesta4xxDerivaARevisionManualSinReintentar() {
        PadronFalso padron = new PadronFalso(falla(new PadronException.Rechazo(400, null)), coincide(true));

        ResultadoVerificacion r = new VerificacionService(padron, PROPS).verificar("30111222", "Ana");

        assertThat(r.estado()).isEqualTo(EstadoSolicitud.REVISION_MANUAL);
        assertThat(r.motivo()).isEqualTo("Padrón rechazó la consulta (HTTP 400)");
        assertThat(padron.intentos).containsExactly(1);
    }

    @Test
    void enmascaraElDocumentoParaLogs() {
        assertThat(Documentos.enmascarar("30111222")).isEqualTo("****1222");
        assertThat(Documentos.enmascarar("123")).isEqualTo("****");
    }

    private static final class PadronFalso implements PadronClient {
        private final Deque<Supplier<Boolean>> respuestas;
        private final List<Integer> intentos = new ArrayList<>();

        PadronFalso(Supplier<Boolean> primera) {
            this(List.of(primera));
        }

        PadronFalso(Supplier<Boolean> primera, Supplier<Boolean> segunda) {
            this(List.of(primera, segunda));
        }

        PadronFalso(List<Supplier<Boolean>> respuestas) {
            this.respuestas = new ArrayDeque<>(respuestas);
        }

        @Override
        public boolean verificar(String numeroDocumento, String nombreCompleto, int intento) {
            intentos.add(intento);
            return respuestas.removeFirst().get();
        }
    }
}
