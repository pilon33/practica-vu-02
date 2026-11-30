package com.practica.onboarding.infrastructure.padron;

import java.net.SocketTimeoutException;
import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;

import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class PadronHttpClient implements PadronClient {

    static final String HEADER_INTENTO = "X-Intento";

    private final RestClient restClient;

    public PadronHttpClient(PadronProperties properties, RestClient.Builder builder) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(properties.connectTimeout())
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.timeout());
        this.restClient = builder
                .baseUrl(properties.baseUrl())
                .requestFactory(requestFactory)
                .build();
    }

    @Override
    public boolean verificar(String numeroDocumento, String nombreCompleto, int intento) {
        try {
            RespuestaPadron respuesta = restClient.post()
                    .uri("/verificaciones")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header(HEADER_INTENTO, Integer.toString(intento))
                    .body(new ConsultaPadron(numeroDocumento, nombreCompleto))
                    .retrieve()
                    .body(RespuestaPadron.class);
            if (respuesta == null) {
                throw new PadronException.NoDisponible("El padrón respondió sin cuerpo", null);
            }
            return respuesta.coincide();
        } catch (HttpServerErrorException e) {
            throw new PadronException.NoDisponible("El padrón respondió HTTP " + e.getStatusCode().value(), e);
        } catch (HttpClientErrorException e) {
            throw new PadronException.Rechazo(e.getStatusCode().value(), e);
        } catch (ResourceAccessException e) {
            if (esTimeout(e)) {
                throw new PadronException.Timeout("El padrón excedió el tiempo de respuesta", e);
            }
            throw new PadronException.NoDisponible("No se pudo conectar con el padrón", e);
        } catch (RestClientException e) {
            throw new PadronException.NoDisponible("Respuesta inválida del padrón", e);
        }
    }

    private static boolean esTimeout(Throwable error) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t instanceof HttpTimeoutException || t instanceof SocketTimeoutException) {
                return true;
            }
        }
        return false;
    }

    record ConsultaPadron(String numeroDocumento, String nombreCompleto) {
    }

    record RespuestaPadron(boolean coincide) {
    }
}
