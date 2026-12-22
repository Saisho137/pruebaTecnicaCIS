package co.com.proteccion.cis.retiros.model.simulacion.gateways;

import co.com.proteccion.cis.retiros.model.simulacion.Simulacion;
import java.util.UUID;
import reactor.core.publisher.Mono;

/** Lado de escritura (CQRS, ADR-0003). La simulación es inmutable: solo se inserta. */
public interface SimulacionCommandGateway {

    /** Inserta la simulación; emite {@code ClaveIdempotenciaDuplicadaException} si su clave ya existe. */
    Mono<Void> guardar(Simulacion simulacion);

    /** RN-12: la simulación guardada con esa clave, o vacío. Lectura propia del lado del comando. */
    Mono<Simulacion> buscarPorClaveIdempotencia(UUID claveIdempotencia);
}
