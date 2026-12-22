package co.com.proteccion.cis.retiros.api.http;

import java.util.List;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.CacheControl;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * Cabeceras de endurecimiento en toda respuesta (ADR-0005): sin caché (hay montos del afiliado), {@code nosniff}, sin
 * marcos, sin referrer y CSP {@code default-src 'none'}, relajada solo para Swagger UI, que sirve HTML y scripts.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class CabecerasSeguridadFilter implements WebFilter {

    static final String CSP_API = "default-src 'none'; frame-ancestors 'none'";
    static final String CSP_SWAGGER = "default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; "
            + "img-src 'self' data:; frame-ancestors 'none'";
    private static final List<String> RUTAS_SWAGGER = List.of("/swagger-ui", "/webjars/swagger-ui", "/v3/api-docs");

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        var cabeceras = exchange.getResponse().getHeaders();
        var ruta = exchange.getRequest().getPath().value();
        cabeceras.setCacheControl(CacheControl.noStore());
        cabeceras.set("X-Content-Type-Options", "nosniff");
        cabeceras.set("X-Frame-Options", "DENY");
        cabeceras.set("Referrer-Policy", "no-referrer");
        cabeceras.set(
                "Content-Security-Policy", RUTAS_SWAGGER.stream().anyMatch(ruta::startsWith) ? CSP_SWAGGER : CSP_API);
        return chain.filter(exchange);
    }
}
