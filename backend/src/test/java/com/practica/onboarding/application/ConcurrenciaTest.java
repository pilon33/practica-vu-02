package com.practica.onboarding.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import com.practica.onboarding.application.excepciones.LimiteDiarioExcedidoException;
import com.practica.onboarding.domain.EstadoSolicitud;
import com.practica.onboarding.domain.Solicitud;
import com.practica.onboarding.domain.TransicionInvalidaException;
import com.practica.onboarding.infrastructure.SolicitudRepository;
import com.practica.onboarding.support.Documentos;
import com.practica.onboarding.support.PadronStub;
import com.practica.onboarding.support.TestcontainersConfiguration;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ConcurrenciaTest {

    @Autowired
    SolicitudService service;
    @Autowired
    SolicitudRepository repository;
    @Autowired
    PadronStub padron;

    @Test
    void dosAltasSimultaneasConDosPreviasSoloUnaPasa() throws Exception {
        padron.coincide(true);
        String doc = Documentos.terminadoEn(1);
        repository.save(Solicitud.crear(doc, "Ana Pérez", Instant.now()));
        repository.save(Solicitud.crear(doc, "Ana Pérez", Instant.now()));

        Callable<Object> alta = () -> service.crear(doc, "Ana Pérez");
        List<Object> resultados = enParalelo(List.of(alta, alta));

        assertThat(resultados).filteredOn(Solicitud.class::isInstance).hasSize(1);
        assertThat(resultados).filteredOn(LimiteDiarioExcedidoException.class::isInstance).hasSize(1);
        assertThat(repository.findAll().stream().filter(s -> s.getNumeroDocumento().equals(doc))).hasSize(3);
    }

    @Test
    void dosResolucionesSimultaneasSoloUnaTieneEfecto() throws Exception {
        padron.siempreNoDisponible();
        UUID id = service.crear(Documentos.terminadoEn(9), "Ana Pérez").getId();
        padron.coincide(true);

        List<Object> resultados = enParalelo(List.of(
                () -> service.resolver(id, EstadoSolicitud.APROBADA, "Operador A"),
                () -> service.resolver(id, EstadoSolicitud.RECHAZADA, "Operador B")));

        assertThat(resultados).filteredOn(Solicitud.class::isInstance).hasSize(1);
        assertThat(resultados)
                .filteredOn(r -> r instanceof TransicionInvalidaException
                        || r instanceof ObjectOptimisticLockingFailureException)
                .hasSize(1);
        assertThat(service.obtener(id).getHistorial()).hasSize(3);
    }

    private static List<Object> enParalelo(List<Callable<Object>> lista) throws Exception {
        CountDownLatch largada = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(lista.size())) {
            List<Future<Object>> futuros = new ArrayList<>();
            for (Callable<Object> tarea : lista) {
                futuros.add(pool.submit(() -> {
                    largada.await();
                    try {
                        return tarea.call();
                    } catch (RuntimeException e) {
                        return e;
                    }
                }));
            }
            largada.countDown();
            List<Object> resultados = new ArrayList<>();
            for (Future<Object> futuro : futuros) {
                resultados.add(futuro.get());
            }
            return resultados;
        }
    }
}
