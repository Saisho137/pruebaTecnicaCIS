package co.com.proteccion.cis.retiros.api;

import co.com.proteccion.cis.retiros.api.http.IdentificadorSolicitudFilter;
import co.com.proteccion.cis.retiros.api.http.LimiteSolicitudesExcedidoException;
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
 * Respaldo del advice para lo que no pasa por él: errores de los {@code WebFilter} (límite de solicitudes) y de la
 * escritura de la respuesta. Las rutas inexistentes (404) y los métodos no permitidos (405) los atiende el advice.
 * Usa la misma fábrica, así que la respuesta tiene la forma del envelope. Va antes del manejador por defecto de Spring
 * Boot (orden -1).
 */
@Component
@Order(-2)
public class FallbackWebExceptionHandler implements WebExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(FallbackWebExceptionHandler.class);

    private final ObjectMapper objectMapper;

    public FallbackWebExceptionHandler(ObjectMapper objectMapper) {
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
        if (ex instanceof ResponseStatusException estado) {
            return RespuestasError.de(ErrorApi.porEstado(estado.getStatusCode()));
        }
        log.error("Error no controlado en la solicitud {}", IdentificadorSolicitudFilter.de(exchange), ex);
        return RespuestasError.de(ErrorApi.ERROR_INTERNO);
    }
}
