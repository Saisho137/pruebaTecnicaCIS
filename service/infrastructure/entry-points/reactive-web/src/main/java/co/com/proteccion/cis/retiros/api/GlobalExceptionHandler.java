package co.com.proteccion.cis.retiros.api;

import co.com.proteccion.cis.retiros.api.RespuestaApi.ErrorCampo;
import co.com.proteccion.cis.retiros.api.http.IdentificadorSolicitudFilter;
import co.com.proteccion.cis.retiros.model.simulacion.CalendarioNoDisponibleException;
import co.com.proteccion.cis.retiros.model.simulacion.ClaveIdempotenciaReutilizadaException;
import co.com.proteccion.cis.retiros.model.simulacion.SimulacionNoEncontradaException;
import java.util.Comparator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.buffer.DataBufferLimitException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.ServerWebInputException;

/**
 * Traduce las excepciones de los controladores al envelope (spec §3.3). Ninguna respuesta lleva traza, nombres de
 * clase ni el valor rechazado; la traza de un 500 va solo al log, con el id de la solicitud.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(WebExchangeBindException.class)
    ResponseEntity<RespuestaApi<Void>> validacion(WebExchangeBindException ex) {
        var errores = ex.getFieldErrors().stream()
                .map(campo -> new ErrorCampo(campo.getField(), String.valueOf(campo.getDefaultMessage())))
                .sorted(Comparator.comparing(ErrorCampo::campo).thenComparing(ErrorCampo::mensaje))
                .toList();
        return RespuestasError.de(ErrorApi.VALIDACION, errores);
    }

    @ExceptionHandler(ServerWebInputException.class)
    ResponseEntity<RespuestaApi<Void>> entradaIlegible(ServerWebInputException ex) {
        return RespuestasError.de(excedeTamano(ex) ? ErrorApi.DEMASIADO_GRANDE : ErrorApi.ILEGIBLE);
    }

    @ExceptionHandler(DataBufferLimitException.class)
    ResponseEntity<RespuestaApi<Void>> demasiadoGrande(DataBufferLimitException ex) {
        return RespuestasError.de(ErrorApi.DEMASIADO_GRANDE);
    }

    @ExceptionHandler(SimulacionNoEncontradaException.class)
    ResponseEntity<RespuestaApi<Void>> noEncontrada(SimulacionNoEncontradaException ex) {
        return RespuestasError.de(ErrorApi.SIMULACION_NO_ENCONTRADA);
    }

    @ExceptionHandler(ClaveIdempotenciaReutilizadaException.class)
    ResponseEntity<RespuestaApi<Void>> claveReutilizada(ClaveIdempotenciaReutilizadaException ex) {
        return RespuestasError.de(ErrorApi.CLAVE_IDEMPOTENCIA_REUTILIZADA);
    }

    @ExceptionHandler(CalendarioNoDisponibleException.class)
    ResponseEntity<RespuestaApi<Void>> calendario(CalendarioNoDisponibleException ex) {
        return RespuestasError.de(ErrorApi.CALENDARIO_NO_DISPONIBLE);
    }

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<RespuestaApi<Void>> estado(ResponseStatusException ex) {
        return RespuestasError.de(ErrorApi.porEstado(ex.getStatusCode()));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<RespuestaApi<Void>> inesperado(Exception ex, ServerWebExchange exchange) {
        log.error("Error no controlado en la solicitud {}", IdentificadorSolicitudFilter.de(exchange), ex);
        return RespuestasError.de(ErrorApi.ERROR_INTERNO);
    }

    static boolean excedeTamano(Throwable ex) {
        for (var causa = ex; causa != null; causa = causa.getCause()) {
            if (causa instanceof DataBufferLimitException) {
                return true;
            }
        }
        return false;
    }
}
