package co.com.proteccion.cis.retiros.api;

import co.com.proteccion.cis.retiros.api.http.IdentificadorSolicitudFilter;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebExceptionHandler;
import reactor.core.publisher.Mono;

/**
 * Respaldo del advice para lo que ocurre antes de elegir controlador: filtros (límite de solicitudes), rutas
 * inexistentes y errores del framework. Usa la misma fábrica, así que la respuesta tiene la forma del envelope.
 * Va antes del manejador por defecto de Spring Boot (orden -1).
 */
@Component
@Order(-2)
public class ManejadorErroresRespaldo implements WebExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ManejadorErroresRespaldo.class);

    private final ObjectMapper objectMapper;

    public ManejadorErroresRespaldo(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
        var respuesta = exchange.getResponse();
        if (respuesta.isCommitted()) {
            return Mono.error(ex);
        }
        var entidad = traducir(exchange, ex);
        respuesta.setStatusCode(entidad.getStatusCode());
        respuesta.getHeaders().addAll(entidad.getHeaders());
        respuesta.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        try {
            var cuerpo = objectMapper.writeValueAsBytes(entidad.getBody());
            return respuesta.writeWith(Mono.just(respuesta.bufferFactory().wrap(cuerpo)));
        } catch (JsonProcessingException e) {
            return Mono.error(e);
        }
    }

    private static ResponseEntity<RespuestaApi<Void>> traducir(ServerWebExchange exchange, Throwable ex) {
        if (ex instanceof LimiteSolicitudesExcedidoException limite) {
            return RespuestasError.limiteExcedido(limite);
        }
        if (GlobalExceptionHandler.excedeTamano(ex)) {
            return RespuestasError.de(ErrorApi.DEMASIADO_GRANDE);
        }
        if (ex instanceof ResponseStatusException estado) {
            return RespuestasError.de(ErrorApi.porEstado(estado.getStatusCode()));
        }
        log.error("Error no controlado en la solicitud {}", IdentificadorSolicitudFilter.de(exchange), ex);
        return RespuestasError.de(ErrorApi.ERROR_INTERNO);
    }
}
