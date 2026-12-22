package co.com.proteccion.cis.retiros.usecase.fakes;

import co.com.proteccion.cis.retiros.model.simulacion.ClaveIdempotenciaDuplicadaException;
import co.com.proteccion.cis.retiros.model.simulacion.Simulacion;
import co.com.proteccion.cis.retiros.model.simulacion.gateways.SimulacionCommandGateway;
import co.com.proteccion.cis.retiros.model.simulacion.gateways.SimulacionQueryGateway;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;

/** Doble en memoria de ambos gateways, con el UNIQUE de la clave de idempotencia de la tabla real. */
public final class SimulacionesEnMemoria implements SimulacionCommandGateway, SimulacionQueryGateway {

    private final List<Simulacion> guardadas = new ArrayList<>();
    private Simulacion ganadoraDeCarrera;
    private int escrituras;

    /** Deja una simulación ya guardada antes de la prueba, sin contarla como escritura. */
    public void precargar(Simulacion simulacion) {
        guardadas.add(simulacion);
    }

    /** Simula otra solicitud con la misma clave que se guarda entre la búsqueda y el INSERT de esta. */
    public void competirCon(Simulacion ganadora) {
        this.ganadoraDeCarrera = ganadora;
    }

    @Override
    public Mono<Void> guardar(Simulacion simulacion) {
        return Mono.fromRunnable(() -> {
            escrituras++;
            if (ganadoraDeCarrera != null) {
                guardadas.add(ganadoraDeCarrera);
                ganadoraDeCarrera = null;
            }
            var clave = simulacion.claveIdempotencia();
            if (clave != null && guardadas.stream().anyMatch(s -> clave.equals(s.claveIdempotencia()))) {
                throw new ClaveIdempotenciaDuplicadaException();
            }
            guardadas.add(simulacion);
        });
    }

    @Override
    public Mono<Simulacion> buscarPorClaveIdempotencia(UUID clave) {
        return Mono.fromCallable(() -> guardadas.stream()
                .filter(s -> Objects.equals(clave, s.claveIdempotencia()))
                .findFirst()
                .orElse(null));
    }

    @Override
    public Mono<Simulacion> buscarPorId(UUID id) {
        return Mono.fromCallable(() ->
                guardadas.stream().filter(s -> s.id().equals(id)).findFirst().orElse(null));
    }

    public List<Simulacion> guardadas() {
        return List.copyOf(guardadas);
    }

    public int escrituras() {
        return escrituras;
    }
}
