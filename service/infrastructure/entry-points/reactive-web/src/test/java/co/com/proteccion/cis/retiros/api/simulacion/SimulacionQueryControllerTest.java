package co.com.proteccion.cis.retiros.api.simulacion;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import co.com.proteccion.cis.retiros.model.simulacion.SimulacionNoEncontradaException;
import co.com.proteccion.cis.retiros.usecase.consultarsimulacion.ConsultarSimulacionUseCase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

@WebFluxTest(SimulacionQueryController.class)
class SimulacionQueryControllerTest {

    @Autowired
    private WebTestClient http;

    @MockitoBean
    private ConsultarSimulacionUseCase consultarSimulacion;

    @Test
    @DisplayName("RN-11: 200 con la misma entrada y el mismo resultado guardados")
    void encontrada() {
        when(consultarSimulacion.consultar(Fixtures.ID)).thenReturn(Mono.just(Fixtures.aprobada()));

        http.get()
                .uri(SimulacionApi.BASE + "/{id}", Fixtures.ID)
                .exchange()
                .expectStatus()
                .isOk()
                .expectHeader()
                .contentType(MediaType.APPLICATION_JSON)
                .expectBody()
                .jsonPath("$.codigo")
                .isEqualTo("A00")
                .jsonPath("$.datos.id")
                .isEqualTo(Fixtures.ID.toString())
                .jsonPath("$.datos.valorEmbargos")
                .isEqualTo(8591500.05)
                .jsonPath("$.datos.montoSolicitado")
                .isEqualTo(1300000)
                .jsonPath("$.errores")
                .isEmpty();
    }

    @Test
    @DisplayName("RN-01: id inexistente → 404 con código R99")
    void inexistente() {
        when(consultarSimulacion.consultar(Fixtures.ID))
                .thenReturn(Mono.error(new SimulacionNoEncontradaException(Fixtures.ID)));

        http.get()
                .uri(SimulacionApi.BASE + "/{id}", Fixtures.ID)
                .exchange()
                .expectStatus()
                .isNotFound()
                .expectBody()
                .jsonPath("$.codigo")
                .isEqualTo("R99")
                .jsonPath("$.descripcion")
                .isEqualTo("La simulación no existe")
                .jsonPath("$.datos")
                .isEmpty();
    }

    @Test
    @DisplayName("§3.3: id que no es UUID → 400 SOLICITUD_INVALIDA, no R99")
    void idMalFormado() {
        http.get()
                .uri(SimulacionApi.BASE + "/no-es-uuid")
                .exchange()
                .expectStatus()
                .isBadRequest()
                .expectBody()
                .jsonPath("$.codigo")
                .isEqualTo("SOLICITUD_INVALIDA");
        verifyNoInteractions(consultarSimulacion);
    }

    @Test
    @DisplayName("§3.3: método no permitido → 405 METODO_NO_PERMITIDO")
    void metodoNoPermitido() {
        http.delete()
                .uri(SimulacionApi.BASE + "/{id}", Fixtures.ID)
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.METHOD_NOT_ALLOWED)
                .expectBody()
                .jsonPath("$.codigo")
                .isEqualTo("METODO_NO_PERMITIDO");
    }

    @Test
    @DisplayName("§3.3: Accept sin JSON → 406 SOLICITUD_INVALIDA")
    void noAceptable() {
        when(consultarSimulacion.consultar(Fixtures.ID)).thenReturn(Mono.just(Fixtures.aprobada()));

        http.get()
                .uri(SimulacionApi.BASE + "/{id}", Fixtures.ID)
                .accept(MediaType.TEXT_PLAIN)
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.NOT_ACCEPTABLE)
                .expectBody()
                .jsonPath("$.codigo")
                .isEqualTo("SOLICITUD_INVALIDA");
    }

    @Test
    @DisplayName("§3.3: ruta inexistente → 404 RECURSO_NO_ENCONTRADO con el envelope")
    void rutaInexistente() {
        http.get()
                .uri("/api/v1/no-existe")
                .exchange()
                .expectStatus()
                .isNotFound()
                .expectBody()
                .jsonPath("$.codigo")
                .isEqualTo("RECURSO_NO_ENCONTRADO")
                .jsonPath("$.datos")
                .isEmpty();
    }
}
