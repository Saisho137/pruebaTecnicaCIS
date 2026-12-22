package co.com.proteccion.cis.retiros.usecase.consultarsimulacion;

import co.com.proteccion.cis.retiros.model.simulacion.Simulacion;
import co.com.proteccion.cis.retiros.model.simulacion.SimulacionNoEncontradaException;
import co.com.proteccion.cis.retiros.model.simulacion.gateways.SimulacionQueryGateway;
import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;

/** Consulta: lee una simulación por id y nunca escribe (CQRS). Si no existe, R99 (RN-01). */
public final class ConsultarSimulacionUseCase {

    private final SimulacionQueryGateway simulaciones;

    public ConsultarSimulacionUseCase(SimulacionQueryGateway simulaciones) {
        this.simulaciones = Objects.requireNonNull(simulaciones, "simulaciones");
    }

    public Mono<Simulacion> consultar(UUID id) {
        return simulaciones.buscarPorId(id).switchIfEmpty(Mono.error(() -> new SimulacionNoEncontradaException(id)));
    }
}
