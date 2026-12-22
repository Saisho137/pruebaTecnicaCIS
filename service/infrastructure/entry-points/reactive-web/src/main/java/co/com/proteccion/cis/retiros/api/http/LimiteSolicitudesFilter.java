package co.com.proteccion.cis.retiros.api.http;

import co.com.proteccion.cis.retiros.api.LimiteSolicitudesExcedidoException;
import java.net.InetSocketAddress;
import java.util.Optional;
import java.util.Set;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * Aplica el límite por IP de la conexión (ADR-0005). No usa {@code X-Forwarded-For}: lo controla el cliente. Las
 * sondas de Actuator quedan fuera. El 429 lo escribe el manejador de respaldo con {@code Retry-After}.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 2)
public class LimiteSolicitudesFilter implements WebFilter {

    /** Las sondas no consultan la base; /actuator/health sí (indicador R2DBC) y por eso cuenta para el límite. */
    private static final Set<String> SONDAS = Set.of("/actuator/health/liveness", "/actuator/health/readiness");

    private final LimitadorSolicitudes limitador;

    public LimiteSolicitudesFilter(LimitadorSolicitudes limitador) {
        this.limitador = limitador;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        if (SONDAS.contains(exchange.getRequest().getPath().value())) {
            return chain.filter(exchange);
        }
        return limitador
                .consumir(cliente(exchange))
                .<Mono<Void>>map(espera -> Mono.error(new LimiteSolicitudesExcedidoException(espera)))
                .orElseGet(() -> chain.filter(exchange));
    }

    private static String cliente(ServerWebExchange exchange) {
        return Optional.ofNullable(exchange.getRequest().getRemoteAddress())
                .map(InetSocketAddress::getHostString)
                .orElse("desconocido");
    }
}
