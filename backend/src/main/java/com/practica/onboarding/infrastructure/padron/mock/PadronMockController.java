package com.practica.onboarding.infrastructure.padron.mock;

import java.util.Map;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.practica.onboarding.infrastructure.padron.PadronProperties;

/**
 * Mock del servicio de padrón. Reglas por último dígito del documento:
 * 0 no coincide, 7 falla en el primer intento, 8 tarda más que el timeout,
 * 9 falla siempre, resto coincide.
 */
@RestController
@RequestMapping("/mock/padron")
@ConditionalOnProperty(name = "padron.mock.enabled", havingValue = "true")
public class PadronMockController {

    private final PadronProperties properties;

    public PadronMockController(PadronProperties properties) {
        this.properties = properties;
    }

    @PostMapping("/verificaciones")
    public ResponseEntity<Map<String, Object>> verificar(
            @RequestBody ConsultaMock consulta,
            @RequestHeader(name = "X-Intento", defaultValue = "1") int intento) throws InterruptedException {
        String documento = consulta.numeroDocumento();
        if (documento == null || documento.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "numeroDocumento requerido"));
        }
        char ultimo = documento.charAt(documento.length() - 1);
        return switch (ultimo) {
            case '0' -> ResponseEntity.ok(Map.of("coincide", false));
            case '7' -> intento == 1 ? noDisponible() : ResponseEntity.ok(Map.of("coincide", true));
            case '8' -> {
                Thread.sleep(properties.mock().demora().toMillis());
                yield ResponseEntity.ok(Map.of("coincide", true));
            }
            case '9' -> noDisponible();
            default -> ResponseEntity.ok(Map.of("coincide", true));
        };
    }

    private static ResponseEntity<Map<String, Object>> noDisponible() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("error", "Padrón no disponible"));
    }

    public record ConsultaMock(String numeroDocumento, String nombreCompleto) {
    }
}
