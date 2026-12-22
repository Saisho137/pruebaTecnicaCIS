package co.com.proteccion.cis.retiros.model.simulacion.gateways;

import co.com.proteccion.cis.retiros.model.simulacion.Simulacion;
import java.util.UUID;
import reactor.core.publisher.Mono;

/** Lado de lectura (CQRS, ADR-0003). Nunca escribe. */
public interface SimulacionQueryGateway {

    /** La simulación con ese id, o vacío si no existe (el caso de uso decide R99). */
    Mono<Simulacion> buscarPorId(UUID id);
}
