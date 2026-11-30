package com.practica.onboarding.infrastructure.padron.mock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(PadronMockController.class)
@TestPropertySource(properties = "padron.mock.demora=200ms")
class PadronMockControllerTest {

    @Autowired
    MockMvc mvc;

    @Test
    void terminadoEnCeroNoCoincide() throws Exception {
        consultar("30111220", 1).andExpect(status().isOk()).andExpect(jsonPath("$.coincide").value(false));
    }

    @Test
    void terminadoEnSieteFallaSoloEnElPrimerIntento() throws Exception {
        consultar("30111227", 1).andExpect(status().isServiceUnavailable());
        consultar("30111227", 2).andExpect(status().isOk()).andExpect(jsonPath("$.coincide").value(true));
        consultar("30111227", 1).andExpect(status().isServiceUnavailable());
    }

    @Test
    void terminadoEnOchoTardaLaDemoraConfigurada() throws Exception {
        long inicio = System.nanoTime();
        consultar("30111228", 1).andExpect(status().isOk());
        assertThat((System.nanoTime() - inicio) / 1_000_000).isGreaterThanOrEqualTo(200);
    }

    @Test
    void terminadoEnNueveFallaSiempre() throws Exception {
        for (int intento = 1; intento <= 3; intento++) {
            consultar("30111229", intento).andExpect(status().isServiceUnavailable());
        }
    }

    @Test
    void restoCoincide() throws Exception {
        consultar("30111221", 1).andExpect(status().isOk()).andExpect(jsonPath("$.coincide").value(true));
        consultar("3011125", 1).andExpect(status().isOk()).andExpect(jsonPath("$.coincide").value(true));
    }

    private ResultActions consultar(String doc, int intento) throws Exception {
        return mvc.perform(post("/mock/padron/verificaciones")
                .contentType(MediaType.APPLICATION_JSON)
                .header("X-Intento", intento)
                .content("{\"numeroDocumento\":\"" + doc + "\",\"nombreCompleto\":\"Ana\"}"));
    }
}
