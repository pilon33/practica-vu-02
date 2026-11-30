package com.practica.onboarding.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.practica.onboarding.domain.EstadoSolicitud;
import com.practica.onboarding.domain.Solicitud;
import com.practica.onboarding.infrastructure.SolicitudRepository;
import com.practica.onboarding.support.Documentos;
import com.practica.onboarding.support.PadronStub;
import com.practica.onboarding.support.TestcontainersConfiguration;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SolicitudesApiTest {

    private static final MediaType PROBLEM = MediaType.APPLICATION_PROBLEM_JSON;

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;
    @Autowired
    PadronStub padron;
    @Autowired
    SolicitudRepository repository;

    @BeforeEach
    void padronCoincide() {
        padron.coincide(true);
    }

    // --- Alta y verificación

    @Test
    void altaValidaQuedaAprobadaConHistorialYLocation() throws Exception {
        String doc = Documentos.terminadoEn(1);

        crear(doc, "  Ana Pérez  ")
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", matchesPattern(".*/api/solicitudes/[0-9a-f-]{36}$")))
                .andExpect(jsonPath("$.numeroDocumento").value(doc))
                .andExpect(jsonPath("$.nombreCompleto").value("Ana Pérez"))
                .andExpect(jsonPath("$.estado").value("APROBADA"))
                .andExpect(jsonPath("$.fechaCreacion").exists())
                .andExpect(jsonPath("$.fechaActualizacion").exists())
                .andExpect(jsonPath("$.historial", hasSize(2)))
                .andExpect(jsonPath("$.historial[0].estadoAnterior", nullValue()))
                .andExpect(jsonPath("$.historial[0].estadoNuevo").value("PENDIENTE"))
                .andExpect(jsonPath("$.historial[0].motivo").value("Solicitud creada"))
                .andExpect(jsonPath("$.historial[1].estadoAnterior").value("PENDIENTE"))
                .andExpect(jsonPath("$.historial[1].estadoNuevo").value("APROBADA"))
                .andExpect(jsonPath("$.historial[1].motivo").value("Identidad verificada en padrón"));
    }

    @Test
    void datosQueNoCoincidenQuedanRechazados() throws Exception {
        padron.coincide(false);

        crear(Documentos.terminadoEn(0), "Ana Pérez")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("RECHAZADA"))
                .andExpect(jsonPath("$.historial[1].motivo").value("Datos no coinciden con el padrón"));
    }

    @Test
    void padronCaidoTrasTresIntentosQuedaEnRevisionManual() throws Exception {
        padron.siempreNoDisponible();

        crear(Documentos.terminadoEn(9), "Ana Pérez")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("REVISION_MANUAL"))
                .andExpect(jsonPath("$.historial[1].motivo").value("Padrón no disponible tras 3 intentos"));
        assertThat(padron.llamadas()).isEqualTo(3);
    }

    @Test
    void fallaYReintentoExitosoQuedaAprobada() throws Exception {
        padron.responder((doc, intento) -> {
            if (intento == 1) {
                throw new com.practica.onboarding.infrastructure.padron.PadronException.NoDisponible("503", null);
            }
            return true;
        });

        crear(Documentos.terminadoEn(7), "Ana Pérez")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("APROBADA"));
        assertThat(padron.llamadas()).isEqualTo(2);
    }

    @Test
    void padronLentoQuedaEnRevisionManualPorTimeout() throws Exception {
        padron.timeout();

        crear(Documentos.terminadoEn(8), "Ana Pérez")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("REVISION_MANUAL"))
                .andExpect(jsonPath("$.historial[1].motivo").value("Padrón excedió el tiempo de respuesta (2s)"));
        assertThat(padron.llamadas()).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"12ab567", "123456", "123456789", ""})
    void documentoInvalidoDevuelve400SinPersistir(String doc) throws Exception {
        long antes = repository.count();

        crear(doc, "Ana Pérez")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM))
                .andExpect(jsonPath("$.codigo").value("VALIDACION"))
                .andExpect(jsonPath("$.errores[0].campo").value("numeroDocumento"));
        assertThat(repository.count()).isEqualTo(antes);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  a  ", "ab"})
    void nombreInvalidoDevuelve400(String nombre) throws Exception {
        crear(Documentos.terminadoEn(1), nombre)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION"))
                .andExpect(jsonPath("$.errores[0].campo").value("nombreCompleto"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"numeroDocumento\":30111221,\"nombreCompleto\":\"Ana Pérez\"}",
            "{\"numeroDocumento\":\"30111221\",\"nombreCompleto\":true}"})
    void escalarQueNoEsTextoDondeVaTextoDevuelve400SinPersistir(String cuerpo) throws Exception {
        long antes = repository.count();

        mvc.perform(post("/api/solicitudes").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM))
                .andExpect(jsonPath("$.codigo").value("VALIDACION"));
        assertThat(repository.count()).isEqualTo(antes);
    }

    @Test
    void jsonInvalidoDevuelve400() throws Exception {
        mvc.perform(post("/api/solicitudes").contentType(MediaType.APPLICATION_JSON).content("{\"numeroDocumento\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION"));
    }

    // --- Límite diario

    @Test
    void cuartaSolicitudDelDiaDevuelve422() throws Exception {
        String doc = Documentos.terminadoEn(1);
        for (int i = 0; i < 3; i++) {
            crear(doc, "Ana Pérez").andExpect(status().isCreated());
        }

        crear(doc, "Ana Pérez")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM))
                .andExpect(jsonPath("$.codigo").value("LIMITE_DIARIO_EXCEDIDO"));
        assertThat(repository.findAll().stream().filter(s -> s.getNumeroDocumento().equals(doc))).hasSize(3);
    }

    @Test
    void solicitudesDeAyerNoCuentanParaElLimite() throws Exception {
        String doc = Documentos.terminadoEn(1);
        Instant ayer = Instant.now().minus(Duration.ofDays(1));
        for (int i = 0; i < 3; i++) {
            repository.save(Solicitud.crear(doc, "Ana Pérez", ayer));
        }

        crear(doc, "Ana Pérez").andExpect(status().isCreated());
    }

    // --- Consulta y listado

    @Test
    void consultaPorIdDevuelveHistorial() throws Exception {
        UUID id = idDe(crear(Documentos.terminadoEn(1), "Ana Pérez"));

        mvc.perform(get("/api/solicitudes/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.historial", hasSize(2)));
    }

    @Test
    void consultaDeIdInexistenteDevuelve404() throws Exception {
        mvc.perform(get("/api/solicitudes/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM))
                .andExpect(jsonPath("$.codigo").value("SOLICITUD_NO_ENCONTRADA"));
    }

    @Test
    void listadoFiltraPorEstadoYPagina() throws Exception {
        padron.siempreNoDisponible();
        crear(Documentos.terminadoEn(9), "Ana Pérez");
        crear(Documentos.terminadoEn(9), "Ana Pérez");
        padron.coincide(true);
        crear(Documentos.terminadoEn(1), "Ana Pérez");

        mvc.perform(get("/api/solicitudes").param("estado", "REVISION_MANUAL").param("page", "0").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[*].estado", everyItem(is("REVISION_MANUAL"))))
                .andExpect(jsonPath("$.content[0].historial").doesNotExist())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(1))
                .andExpect(jsonPath("$.totalElements").isNumber())
                .andExpect(jsonPath("$.totalPages").isNumber());
    }

    @Test
    void listadoSinFiltroOrdenaDelMasRecienteAlMasViejo() throws Exception {
        crear(Documentos.terminadoEn(1), "Ana Pérez");
        crear(Documentos.terminadoEn(2), "Ana Pérez");

        String cuerpo = mvc.perform(get("/api/solicitudes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.content.length()", lessThanOrEqualTo(20)))
                .andReturn().getResponse().getContentAsString();

        List<Instant> fechas = json.readTree(cuerpo).get("content").findValues("fechaCreacion").stream()
                .map(JsonNode::asText).map(Instant::parse).toList();
        assertThat(fechas).isSortedAccordingTo((a, b) -> b.compareTo(a));
    }

    @ParameterizedTest
    @ValueSource(strings = {"estado=OTRO", "size=0", "size=101", "page=-1"})
    void parametrosDeListadoInvalidosDevuelven400(String query) throws Exception {
        mvc.perform(get("/api/solicitudes?" + query))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM))
                .andExpect(jsonPath("$.codigo").value("VALIDACION"));
    }

    // --- Resolución manual

    @Test
    void aprobarEnRevisionManual() throws Exception {
        UUID id = enRevisionManual();

        resolver(id, "APROBADA", "Documentación verificada por operador")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("APROBADA"))
                .andExpect(jsonPath("$.historial", hasSize(3)))
                .andExpect(jsonPath("$.historial[2].estadoAnterior").value("REVISION_MANUAL"))
                .andExpect(jsonPath("$.historial[2].estadoNuevo").value("APROBADA"))
                .andExpect(jsonPath("$.historial[2].motivo").value("Documentación verificada por operador"));
    }

    @Test
    void rechazarEnRevisionManual() throws Exception {
        UUID id = enRevisionManual();

        resolver(id, "RECHAZADA", "Datos inconsistentes")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("RECHAZADA"));
    }

    @Test
    void unaSolicitudResueltaNoCambiaMas() throws Exception {
        UUID id = enRevisionManual();
        resolver(id, "APROBADA", "Documentación verificada").andExpect(status().isOk());

        resolver(id, "RECHAZADA", "Cambio de opinión")
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM))
                .andExpect(jsonPath("$.codigo").value("TRANSICION_INVALIDA"));
        mvc.perform(get("/api/solicitudes/{id}", id))
                .andExpect(jsonPath("$.estado").value("APROBADA"))
                .andExpect(jsonPath("$.historial", hasSize(3)));
    }

    @Test
    void resolverUnaAprobadaPorVerificacionDevuelve409() throws Exception {
        UUID id = idDe(crear(Documentos.terminadoEn(1), "Ana Pérez"));

        resolver(id, "RECHAZADA", "No corresponde")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("TRANSICION_INVALIDA"));
    }

    @Test
    void resolverUnaPendienteDevuelve409() throws Exception {
        UUID id = repository.save(Solicitud.crear(Documentos.terminadoEn(1), "Ana Pérez", Instant.now())).getId();

        resolver(id, "APROBADA", "Sin verificar")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("TRANSICION_INVALIDA"));
        assertThat(repository.findById(id)).get().extracting(Solicitud::getEstado).isEqualTo(EstadoSolicitud.PENDIENTE);
    }

    @Test
    void resolucionSinMotivoODecisionInvalidaDevuelve400() throws Exception {
        UUID id = enRevisionManual();

        mvc.perform(post("/api/solicitudes/{id}/resolucion", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APROBADA\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION"));
        resolver(id, "PENDIENTE", "Motivo válido")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION"));
    }

    @Test
    void resolverInexistenteDevuelve404() throws Exception {
        resolver(UUID.randomUUID(), "APROBADA", "Motivo válido")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("SOLICITUD_NO_ENCONTRADA"));
    }

    // --- helpers

    private ResultActions crear(String doc, String nombre) throws Exception {
        String cuerpo = json.writeValueAsString(new Alta(doc, nombre));
        return mvc.perform(post("/api/solicitudes").contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private ResultActions resolver(UUID id, String decision, String motivo) throws Exception {
        String cuerpo = json.writeValueAsString(new Resolucion(decision, motivo));
        return mvc.perform(post("/api/solicitudes/{id}/resolucion", id)
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private UUID enRevisionManual() throws Exception {
        padron.siempreNoDisponible();
        UUID id = idDe(crear(Documentos.terminadoEn(9), "Ana Pérez"));
        padron.coincide(true);
        return id;
    }

    private UUID idDe(ResultActions resultado) throws Exception {
        String cuerpo = resultado.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return UUID.fromString(json.readTree(cuerpo).get("id").asText());
    }

    private record Alta(String numeroDocumento, String nombreCompleto) {
    }

    private record Resolucion(String decision, String motivo) {
    }
}
