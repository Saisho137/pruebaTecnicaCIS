package co.com.proteccion.cis.retiros.api.http;

import co.com.proteccion.cis.retiros.api.simulacion.SimulacionQueryController;
import co.com.proteccion.cis.retiros.usecase.consultarsimulacion.ConsultarSimulacionUseCase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;

@WebFluxTest(
        controllers = SimulacionQueryController.class,
        properties = {"retiros.limite-solicitudes.por-ventana=2", "retiros.limite-solicitudes.ventana=1m"})
class LimiteSolicitudesFilterTest {

    @Autowired
    private WebTestClient http;

    @MockitoBean
    private ConsultarSimulacionUseCase consultarSimulacion;

    @Test
    @DisplayName("§3.3/ADR-0005: superar el límite → 429 con Retry-After; solo las sondas quedan fuera del límite")
    void limiteExcedido() {
        var ruta = "/api/v1/retiros-parciales/simulaciones/no-es-uuid";
        http.get().uri(ruta).exchange().expectStatus().isBadRequest();
        http.get().uri(ruta).exchange().expectStatus().isBadRequest();

        http.get()
                .uri(ruta)
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.TOO_MANY_REQUESTS)
                .expectHeader()
                .valueEquals("Retry-After", "60")
                .expectHeader()
                .exists(IdentificadorSolicitudFilter.CABECERA)
                .expectBody()
                .jsonPath("$.codigo")
                .isEqualTo("LIMITE_SOLICITUDES_EXCEDIDO")
                .jsonPath("$.datos")
                .isEmpty()
                .jsonPath("$.errores")
                .isEmpty();

        http.get().uri("/actuator/health/liveness").exchange().expectStatus().isNotFound();
        http.get().uri("/actuator/health/readiness").exchange().expectStatus().isNotFound();
        http.get().uri("/actuator/health").exchange().expectStatus().isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }
}
