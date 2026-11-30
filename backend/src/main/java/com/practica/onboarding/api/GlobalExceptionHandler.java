package com.practica.onboarding.api;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.Nullable;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import com.practica.onboarding.application.excepciones.LimiteDiarioExcedidoException;
import com.practica.onboarding.application.excepciones.SolicitudNoEncontradaException;
import com.practica.onboarding.application.excepciones.ValidacionException;
import com.practica.onboarding.domain.TransicionInvalidaException;

import jakarta.validation.ConstraintViolationException;

@RestControllerAdvice(basePackageClasses = SolicitudesController.class)
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    static final String VALIDACION = "VALIDACION";
    static final String LIMITE_DIARIO_EXCEDIDO = "LIMITE_DIARIO_EXCEDIDO";
    static final String SOLICITUD_NO_ENCONTRADA = "SOLICITUD_NO_ENCONTRADA";
    static final String TRANSICION_INVALIDA = "TRANSICION_INVALIDA";

    private static final String TITULO_DATOS_INVALIDOS = "Datos inválidos";
    private static final String DETALLE_DATOS_INVALIDOS = "La solicitud tiene datos inválidos";

    @ExceptionHandler(LimiteDiarioExcedidoException.class)
    ProblemDetail limiteDiario(LimiteDiarioExcedidoException e) {
        return problema(HttpStatus.UNPROCESSABLE_ENTITY, "Límite diario excedido", e.getMessage(), LIMITE_DIARIO_EXCEDIDO);
    }

    @ExceptionHandler(SolicitudNoEncontradaException.class)
    ProblemDetail noEncontrada(SolicitudNoEncontradaException e) {
        return problema(HttpStatus.NOT_FOUND, "Solicitud no encontrada", e.getMessage(), SOLICITUD_NO_ENCONTRADA);
    }

    @ExceptionHandler(TransicionInvalidaException.class)
    ProblemDetail transicionInvalida(TransicionInvalidaException e) {
        return problema(HttpStatus.CONFLICT, "Transición inválida", e.getMessage(), TRANSICION_INVALIDA);
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ProblemDetail conflictoConcurrente(ObjectOptimisticLockingFailureException e) {
        return problema(HttpStatus.CONFLICT, "Transición inválida",
                "La solicitud fue modificada en paralelo; recargá su estado", TRANSICION_INVALIDA);
    }

    @ExceptionHandler(ValidacionException.class)
    ProblemDetail validacion(ValidacionException e) {
        ProblemDetail problema = problema(HttpStatus.BAD_REQUEST, TITULO_DATOS_INVALIDOS, e.getMessage(), VALIDACION);
        problema.setProperty("errores", List.of(error(e.getCampo(), e.getMessage())));
        return problema;
    }

    @ExceptionHandler(ConstraintViolationException.class)
    ProblemDetail violaciones(ConstraintViolationException e) {
        ProblemDetail problema = problema(HttpStatus.BAD_REQUEST, TITULO_DATOS_INVALIDOS, "Parámetros inválidos", VALIDACION);
        problema.setProperty("errores", e.getConstraintViolations().stream()
                .map(v -> error(ultimoNodo(v.getPropertyPath().toString()), v.getMessage()))
                .toList());
        return problema;
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
                                                                  HttpHeaders headers, HttpStatusCode status,
                                                                  WebRequest request) {
        ProblemDetail problema = ex.getBody();
        problema.setProperty("errores", ex.getBindingResult().getFieldErrors().stream()
                .map(GlobalExceptionHandler::error)
                .toList());
        return handleExceptionInternal(ex, problema, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
                                                                            HttpHeaders headers,
                                                                            HttpStatusCode status,
                                                                            WebRequest request) {
        ProblemDetail problema = ex.getBody();
        problema.setProperty("errores", ex.getParameterValidationResults().stream()
                .flatMap(r -> r.getResolvableErrors().stream()
                        .map(err -> error(r.getMethodParameter().getParameterName(), err.getDefaultMessage())))
                .toList());
        return handleExceptionInternal(ex, problema, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, @Nullable Object body, HttpHeaders headers,
                                                             HttpStatusCode statusCode, WebRequest request) {
        ResponseEntity<Object> respuesta = super.handleExceptionInternal(ex, body, headers, statusCode, request);
        if (respuesta != null && respuesta.getBody() instanceof ProblemDetail problema
                && statusCode.value() == HttpStatus.BAD_REQUEST.value()) {
            problema.setTitle(TITULO_DATOS_INVALIDOS);
            problema.setDetail(DETALLE_DATOS_INVALIDOS);
            problema.setProperty("codigo", VALIDACION);
        }
        return respuesta;
    }

    private static ProblemDetail problema(HttpStatus status, String titulo, String detalle, String codigo) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalle);
        problema.setTitle(titulo);
        problema.setProperty("codigo", codigo);
        return problema;
    }

    private static Map<String, String> error(FieldError fieldError) {
        return error(fieldError.getField(), fieldError.getDefaultMessage());
    }

    private static Map<String, String> error(@Nullable String campo, @Nullable String mensaje) {
        return Map.of("campo", campo == null ? "" : campo, "mensaje", mensaje == null ? "inválido" : mensaje);
    }

    private static String ultimoNodo(String path) {
        int punto = path.lastIndexOf('.');
        return punto < 0 ? path : path.substring(punto + 1);
    }
}
