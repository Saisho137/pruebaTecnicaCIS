package co.com.proteccion.cis.retiros.api.http;

import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * {@code X-Request-Id} (ADR-0005): reutiliza el del cliente solo si cumple {@code ^[\w-]{8,64}$} (nada que pueda
 * inyectarse en los logs); si no, genera un UUID. Lo devuelve en la respuesta y lo deja en el exchange para los logs.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class IdentificadorSolicitudFilter implements WebFilter {

    public static final String CABECERA = "X-Request-Id";
    static final String ATRIBUTO = IdentificadorSolicitudFilter.class.getName() + ".id";
    private static final Pattern VALIDO = Pattern.compile("^[\\w-]{8,64}$");

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        var recibido = exchange.getRequest().getHeaders().getFirst(CABECERA);
        var id = recibido != null && VALIDO.matcher(recibido).matches()
                ? recibido
                : UUID.randomUUID().toString();
        exchange.getAttributes().put(ATRIBUTO, id);
        exchange.getResponse().getHeaders().set(CABECERA, id);
        return chain.filter(exchange);
    }

    /** El id de la solicitud en curso, o "sin-id" si el filtro no corrió. */
    public static String de(ServerWebExchange exchange) {
        return exchange.getAttributeOrDefault(ATRIBUTO, "sin-id");
    }
}
