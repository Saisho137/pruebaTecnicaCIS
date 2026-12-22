package co.com.proteccion.cis.retiros.model.simulacion.gateways;

import co.com.proteccion.cis.retiros.model.simulacion.CalendarioFestivos;
import reactor.core.publisher.Mono;

/** Fuente del calendario de festivos con su cobertura (RN-09). */
public interface CalendarioFestivosGateway {

    Mono<CalendarioFestivos> obtener();
}
