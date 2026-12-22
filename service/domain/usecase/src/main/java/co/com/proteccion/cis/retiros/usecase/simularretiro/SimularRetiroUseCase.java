package co.com.proteccion.cis.retiros.usecase.simularretiro;

import co.com.proteccion.cis.retiros.model.simulacion.CalendarioNoDisponibleException;
import co.com.proteccion.cis.retiros.model.simulacion.ClaveIdempotenciaDuplicadaException;
import co.com.proteccion.cis.retiros.model.simulacion.ClaveIdempotenciaReutilizadaException;
import co.com.proteccion.cis.retiros.model.simulacion.PoliticaRetiro;
import co.com.proteccion.cis.retiros.model.simulacion.Simulacion;
import co.com.proteccion.cis.retiros.model.simulacion.SolicitudRetiro;
import co.com.proteccion.cis.retiros.model.simulacion.gateways.CalendarioFestivosGateway;
import co.com.proteccion.cis.retiros.model.simulacion.gateways.SimulacionCommandGateway;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;
import reactor.core.publisher.Mono;

/**
 * Comando: simula el retiro y guarda la simulación una vez (RN-11). Con clave de idempotencia, una repetición devuelve
 * la simulación ya guardada sin volver a evaluar (RN-12).
 */
public final class SimularRetiroUseCase {

    private final PoliticaRetiro politica;
    private final CalendarioFestivosGateway calendario;
    private final SimulacionCommandGateway simulaciones;
    private final Clock clock;
    private final Supplier<UUID> generadorId;

    public SimularRetiroUseCase(
            PoliticaRetiro politica,
            CalendarioFestivosGateway calendario,
            SimulacionCommandGateway simulaciones,
            Clock clock,
            Supplier<UUID> generadorId) {
        this.politica = Objects.requireNonNull(politica, "politica");
        this.calendario = Objects.requireNonNull(calendario, "calendario");
        this.simulaciones = Objects.requireNonNull(simulaciones, "simulaciones");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.generadorId = Objects.requireNonNull(generadorId, "generadorId");
    }

    public Mono<SimulacionRegistrada> simular(SolicitudRetiro solicitud) {
        return crear(solicitud, null).map(SimulacionRegistrada::nueva);
    }

    public Mono<SimulacionRegistrada> simular(SolicitudRetiro solicitud, UUID claveIdempotencia) {
        Objects.requireNonNull(claveIdempotencia, "claveIdempotencia");
        return repetir(solicitud, claveIdempotencia)
                .switchIfEmpty(Mono.defer(() -> crear(solicitud, claveIdempotencia)
                        .map(SimulacionRegistrada::nueva)
                        // Otra solicitud con la misma clave ganó la carrera al INSERT: se responde con la ganadora.
                        .onErrorResume(
                                ClaveIdempotenciaDuplicadaException.class,
                                duplicada ->
                                        repetir(solicitud, claveIdempotencia).switchIfEmpty(Mono.error(duplicada)))));
    }

    private Mono<SimulacionRegistrada> repetir(SolicitudRetiro solicitud, UUID claveIdempotencia) {
        return simulaciones.buscarPorClaveIdempotencia(claveIdempotencia).map(guardada -> {
            if (!guardada.solicitud().huella().equals(solicitud.huella())) {
                throw new ClaveIdempotenciaReutilizadaException();
            }
            return SimulacionRegistrada.repeticion(guardada);
        });
    }

    private Mono<Simulacion> crear(SolicitudRetiro solicitud, UUID claveIdempotencia) {
        return calendario
                .obtener()
                .switchIfEmpty(Mono.error(CalendarioNoDisponibleException::new))
                .map(festivos -> politica.evaluar(solicitud, festivos))
                .map(resultado -> new Simulacion(
                        generadorId.get(),
                        solicitud,
                        resultado,
                        // TIMESTAMPTZ guarda microsegundos: el POST y el GET deben devolver el mismo instante.
                        clock.instant().truncatedTo(ChronoUnit.MICROS),
                        claveIdempotencia))
                .flatMap(simulacion -> simulaciones.guardar(simulacion).thenReturn(simulacion));
    }
}
