package co.com.proteccion.cis.retiros.api.http;

import static org.assertj.core.api.Assertions.assertThat;

import co.com.proteccion.cis.retiros.api.simulacion.SimulacionQueryController;
import co.com.proteccion.cis.retiros.usecase.consultarsimulacion.ConsultarSimulacionUseCase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;

@WebFluxTest(SimulacionQueryController.class)
class CabecerasHttpTest {

    private static final String RUTA = "/api/v1/retiros-parciales/simulaciones/no-es-uuid";

    @Autowired
    private WebTestClient http;

    @MockitoBean
    private ConsultarSimulacionUseCase consultarSimulacion;

    @Test
    @DisplayName("ADR-0005: reutiliza un X-Request-Id válido del cliente")
    void reutilizaRequestId() {
        http.get()
                .uri(RUTA)
                .header(IdentificadorSolicitudFilter.CABECERA, "abc-12345")
                .exchange()
                .expectHeader()
                .valueEquals(IdentificadorSolicitudFilter.CABECERA, "abc-12345");
    }

    @Test
    @DisplayName("ADR-0005: un X-Request-Id inválido (inyección en logs) se reemplaza por un UUID")
    void reemplazaRequestIdInvalido() {
        http.get()
                .uri(RUTA)
                .header(IdentificadorSolicitudFilter.CABECERA, "x\r\nforjado")
                .exchange()
                .expectHeader()
                .value(
                        IdentificadorSolicitudFilter.CABECERA,
                        id -> assertThat(id).matches("[0-9a-f-]{36}"));
    }

    @Test
    @DisplayName("ADR-0005: toda respuesta, incluidos los errores, lleva las cabeceras de endurecimiento")
    void cabecerasDeSeguridad() {
        http.get()
                .uri(RUTA)
                .exchange()
                .expectHeader()
                .valueEquals("Cache-Control", "no-store")
                .expectHeader()
                .valueEquals("X-Content-Type-Options", "nosniff")
                .expectHeader()
                .valueEquals("X-Frame-Options", "DENY")
                .expectHeader()
                .valueEquals("Referrer-Policy", "no-referrer")
                .expectHeader()
                .valueEquals("Content-Security-Policy", CabecerasSeguridadFilter.CSP_API);
    }

    @Test
    @DisplayName("ADR-0005: la CSP se relaja solo para Swagger UI")
    void cspDeSwagger() {
        http.get()
                .uri("/webjars/swagger-ui/index.html")
                .exchange()
                .expectHeader()
                .valueEquals("Content-Security-Policy", CabecerasSeguridadFilter.CSP_SWAGGER);
    }
}
