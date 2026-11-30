package com.practica.onboarding.application;

import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.practica.onboarding.domain.EstadoSolicitud;
import com.practica.onboarding.infrastructure.padron.PadronClient;
import com.practica.onboarding.infrastructure.padron.PadronException;
import com.practica.onboarding.infrastructure.padron.PadronProperties;

@Service
public class VerificacionService {

    static final String MOTIVO_COINCIDE = "Identidad verificada en padrón";
    static final String MOTIVO_NO_COINCIDE = "Datos no coinciden con el padrón";

    private static final Logger log = LoggerFactory.getLogger(VerificacionService.class);

    private final PadronClient padronClient;
    private final int maxIntentos;
    private final Duration backoff;
    private final Duration timeout;

    public VerificacionService(PadronClient padronClient, PadronProperties properties) {
        this.padronClient = padronClient;
        this.maxIntentos = properties.maxIntentos();
        this.backoff = properties.backoff();
        this.timeout = properties.timeout();
    }

    public ResultadoVerificacion verificar(String numeroDocumento, String nombreCompleto) {
        String documentoLog = Documentos.enmascarar(numeroDocumento);
        for (int intento = 1; intento <= maxIntentos; intento++) {
            try {
                boolean coincide = padronClient.verificar(numeroDocumento, nombreCompleto, intento);
                log.info("Padrón respondió para {} en intento {}: coincide={}", documentoLog, intento, coincide);
                return coincide
                        ? new ResultadoVerificacion(EstadoSolicitud.APROBADA, MOTIVO_COINCIDE, intento)
                        : new ResultadoVerificacion(EstadoSolicitud.RECHAZADA, MOTIVO_NO_COINCIDE, intento);
            } catch (PadronException.Timeout e) {
                log.warn("Timeout del padrón para {} en intento {}", documentoLog, intento);
                return new ResultadoVerificacion(EstadoSolicitud.REVISION_MANUAL,
                        "Padrón excedió el tiempo de respuesta (%ds)".formatted(timeout.toSeconds()), intento);
            } catch (PadronException.Rechazo e) {
                log.warn("El padrón rechazó la consulta de {} con HTTP {}", documentoLog, e.getStatus());
                return new ResultadoVerificacion(EstadoSolicitud.REVISION_MANUAL,
                        "Padrón rechazó la consulta (HTTP %d)".formatted(e.getStatus()), intento);
            } catch (PadronException.NoDisponible e) {
                log.warn("Padrón no disponible para {} en intento {}/{}: {}",
                        documentoLog, intento, maxIntentos, e.getMessage());
                if (intento < maxIntentos && !esperar()) {
                    break;
                }
            }
        }
        return new ResultadoVerificacion(EstadoSolicitud.REVISION_MANUAL,
                "Padrón no disponible tras %d intentos".formatted(maxIntentos), maxIntentos);
    }

    private boolean esperar() {
        try {
            Thread.sleep(backoff.toMillis());
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    public record ResultadoVerificacion(EstadoSolicitud estado, String motivo, int intentos) {
    }
}
