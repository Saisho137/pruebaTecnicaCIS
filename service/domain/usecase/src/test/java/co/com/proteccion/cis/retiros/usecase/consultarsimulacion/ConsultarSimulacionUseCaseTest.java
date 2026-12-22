package co.com.proteccion.cis.retiros.usecase.consultarsimulacion;

import static org.assertj.core.api.Assertions.assertThat;

import co.com.proteccion.cis.retiros.model.simulacion.CodigoResultado;
import co.com.proteccion.cis.retiros.model.simulacion.ResultadoSimulacion;
import co.com.proteccion.cis.retiros.model.simulacion.Simulacion;
import co.com.proteccion.cis.retiros.model.simulacion.SimulacionNoEncontradaException;
import co.com.proteccion.cis.retiros.usecase.fakes.SimulacionesEnMemoria;
import co.com.proteccion.cis.retiros.usecase.fakes.Solicitudes;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.test.StepVerifier;

class ConsultarSimulacionUseCaseTest {

    private static final UUID ID = UUID.fromString("5f0c2b1e-3d4a-4b5c-8d6e-7f8091a2b3c4");

    private final SimulacionesEnMemoria simulaciones = new SimulacionesEnMemoria();
    private final ConsultarSimulacionUseCase useCase = new ConsultarSimulacionUseCase(simulaciones);

    @Test
    @DisplayName("RN-11: devuelve la simulación guardada tal cual, sin escribir")
    void encuentra() {
        var guardada = new Simulacion(
                ID,
                Solicitudes.viviendaAprobable(),
                ResultadoSimulacion.rechazo(CodigoResultado.R04),
                Instant.EPOCH,
                null);
        simulaciones.precargar(guardada);

        StepVerifier.create(useCase.consultar(ID)).expectNext(guardada).verifyComplete();

        assertThat(simulaciones.escrituras()).isZero();
    }

    @Test
    @DisplayName("RN-01: id inexistente → SimulacionNoEncontradaException (404 R99)")
    void noEncuentra() {
        StepVerifier.create(useCase.consultar(ID))
                .expectErrorSatisfies(e -> assertThat(e)
                        .isInstanceOf(SimulacionNoEncontradaException.class)
                        .hasMessageContaining(ID.toString()))
                .verify();
    }
}
