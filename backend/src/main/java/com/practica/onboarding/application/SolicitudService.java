package com.practica.onboarding.application;

import java.time.Instant;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.practica.onboarding.application.VerificacionService.ResultadoVerificacion;
import com.practica.onboarding.application.excepciones.LimiteDiarioExcedidoException;
import com.practica.onboarding.application.excepciones.SolicitudNoEncontradaException;
import com.practica.onboarding.application.excepciones.ValidacionException;
import com.practica.onboarding.config.OnboardingProperties;
import com.practica.onboarding.domain.EstadoSolicitud;
import com.practica.onboarding.domain.Solicitud;
import com.practica.onboarding.domain.TransicionInvalidaException;
import com.practica.onboarding.infrastructure.BloqueoPorDocumento;
import com.practica.onboarding.infrastructure.SolicitudRepository;

@Service
public class SolicitudService {

    static final int NOMBRE_MIN = 3;
    static final int NOMBRE_MAX = 120;

    private static final Logger log = LoggerFactory.getLogger(SolicitudService.class);

    private final SolicitudRepository repository;
    private final BloqueoPorDocumento bloqueo;
    private final VerificacionService verificacionService;
    private final CalendarioOnboarding calendario;
    private final TransactionTemplate tx;
    private final int limiteDiario;

    public SolicitudService(SolicitudRepository repository,
                            BloqueoPorDocumento bloqueo,
                            VerificacionService verificacionService,
                            CalendarioOnboarding calendario,
                            PlatformTransactionManager transactionManager,
                            OnboardingProperties properties) {
        this.repository = repository;
        this.bloqueo = bloqueo;
        this.verificacionService = verificacionService;
        this.calendario = calendario;
        this.tx = new TransactionTemplate(transactionManager);
        this.limiteDiario = properties.limiteDiario();
    }

    /**
     * Crea la solicitud en PENDIENTE, la verifica contra el padrón fuera de toda
     * transacción y registra el resultado. La llamada externa no retiene conexiones ni locks.
     */
    public Solicitud crear(String numeroDocumento, String nombreCompleto) {
        String nombre = normalizarNombre(nombreCompleto);

        Solicitud creada = tx.execute(status -> {
            bloqueo.bloquear(numeroDocumento);
            Instant ahora = calendario.ahora();
            CalendarioOnboarding.Dia hoy = calendario.diaDe(ahora);
            long delDia = repository.contarCreadasEntre(numeroDocumento, hoy.desde(), hoy.hasta());
            if (delDia >= limiteDiario) {
                throw new LimiteDiarioExcedidoException(limiteDiario);
            }
            return repository.save(Solicitud.crear(numeroDocumento, nombre, ahora));
        });
        UUID id = creada.getId();
        log.info("Solicitud {} creada para {}", id, Documentos.enmascarar(numeroDocumento));

        ResultadoVerificacion resultado = verificacionService.verificar(numeroDocumento, nombre);

        return tx.execute(status -> {
            Solicitud solicitud = buscarConHistorial(id);
            solicitud.transicionarA(resultado.estado(), resultado.motivo(), calendario.ahora());
            log.info("Solicitud {} pasó a {} ({} intentos)", id, resultado.estado(), resultado.intentos());
            return repository.saveAndFlush(solicitud);
        });
    }

    public Solicitud obtener(UUID id) {
        return buscarConHistorial(id);
    }

    public Page<Solicitud> listar(EstadoSolicitud estado, int page, int size) {
        PageRequest pageRequest = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "fechaCreacion"));
        return estado == null ? repository.findAll(pageRequest) : repository.findByEstado(estado, pageRequest);
    }

    public Solicitud resolver(UUID id, EstadoSolicitud decision, String motivo) {
        if (decision != EstadoSolicitud.APROBADA && decision != EstadoSolicitud.RECHAZADA) {
            throw new ValidacionException("decision", "La decisión debe ser APROBADA o RECHAZADA");
        }
        return tx.execute(status -> {
            Solicitud solicitud = buscarConHistorial(id);
            if (solicitud.getEstado() != EstadoSolicitud.REVISION_MANUAL) {
                throw new TransicionInvalidaException(
                        "Solo se pueden resolver solicitudes en REVISION_MANUAL; está en " + solicitud.getEstado());
            }
            solicitud.transicionarA(decision, motivo.trim(), calendario.ahora());
            log.info("Solicitud {} resuelta manualmente como {}", id, decision);
            return repository.saveAndFlush(solicitud);
        });
    }

    private Solicitud buscarConHistorial(UUID id) {
        return repository.findConHistorialById(id).orElseThrow(() -> new SolicitudNoEncontradaException(id));
    }

    private static String normalizarNombre(String nombreCompleto) {
        String nombre = nombreCompleto == null ? "" : nombreCompleto.strip();
        if (nombre.length() < NOMBRE_MIN || nombre.length() > NOMBRE_MAX) {
            throw new ValidacionException("nombreCompleto",
                    "Debe tener entre %d y %d caracteres".formatted(NOMBRE_MIN, NOMBRE_MAX));
        }
        return nombre;
    }
}
