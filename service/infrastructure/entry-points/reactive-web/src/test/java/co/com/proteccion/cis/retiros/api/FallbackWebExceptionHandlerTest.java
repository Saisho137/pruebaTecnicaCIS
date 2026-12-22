package co.com.proteccion.cis.retiros.api;

import static org.assertj.core.api.Assertions.assertThat;

import co.com.proteccion.cis.retiros.api.http.LimiteSolicitudesExcedidoException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ResponseStatusException;
import reactor.test.StepVerifier;

class FallbackWebExceptionHandlerTest {

    private final FallbackWebExceptionHandler manejador = new FallbackWebExceptionHandler(new ObjectMapper());

    private static MockServerWebExchange exchange() {
        return MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/retiros-parciales/simulaciones"));
    }

    private static void cuerpo(MockServerWebExchange exchange, String esperado) {
        StepVerifier.create(exchange.getResponse().getBodyAsString())
                .assertNext(json -> assertThat(json).isEqualTo(esperado))
                .verifyComplete();
    }

    @Test
    @DisplayName("§3.3: un error inesperado en un filtro → 500 ERROR_INTERNO sin el mensaje interno")
    void errorInterno() {
        var exchange = exchange();

        StepVerifier.create(manejador.handle(exchange, new IllegalStateException("detalle interno secreto")))
                .verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(exchange.getResponse().getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        cuerpo(
                exchange,
                "{\"codigo\":\"ERROR_INTERNO\",\"descripcion\":\"Error interno\",\"datos\":null,\"errores\":[]}");
    }

    @Test
    @DisplayName("§3.3: un estado del framework se traduce con el mismo envelope")
    void estadoDelFramework() {
        var exchange = exchange();

        StepVerifier.create(manejador.handle(exchange, new ResponseStatusException(HttpStatus.NOT_FOUND)))
                .verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        cuerpo(
                exchange,
                "{\"codigo\":\"RECURSO_NO_ENCONTRADO\",\"descripcion\":\"El recurso no existe\",\"datos\":null,"
                        + "\"errores\":[]}");
    }

    @Test
    @DisplayName("ADR-0005: el límite excedido → 429 con Retry-After")
    void limiteExcedido() {
        var exchange = exchange();

        StepVerifier.create(manejador.handle(exchange, new LimiteSolicitudesExcedidoException(Duration.ofSeconds(7))))
                .verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(exchange.getResponse().getHeaders().getFirst("Retry-After")).isEqualTo("7");
    }

    @Test
    @DisplayName("Con la respuesta ya comprometida no se reescribe: el error se propaga")
    void respuestaComprometida() {
        var exchange = exchange();
        var error = new IllegalStateException("tarde");

        StepVerifier.create(exchange.getResponse().setComplete().then(manejador.handle(exchange, error)))
                .expectErrorMatches(e -> e == error)
                .verify();
    }
}
