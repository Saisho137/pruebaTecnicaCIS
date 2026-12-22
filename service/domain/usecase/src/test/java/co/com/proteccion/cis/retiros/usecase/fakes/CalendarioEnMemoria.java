package co.com.proteccion.cis.retiros.usecase.fakes;

import co.com.proteccion.cis.retiros.model.simulacion.CalendarioFestivos;
import co.com.proteccion.cis.retiros.model.simulacion.gateways.CalendarioFestivosGateway;
import java.time.LocalDate;
import java.util.Set;
import reactor.core.publisher.Mono;

/** Calendario 2025–2027 con el festivo del 2026-05-01, suficiente para los casos de uso. */
public final class CalendarioEnMemoria implements CalendarioFestivosGateway {

    private int consultas;

    @Override
    public Mono<CalendarioFestivos> obtener() {
        return Mono.fromCallable(() -> {
            consultas++;
            return new CalendarioFestivos(
                    LocalDate.parse("2025-01-01"),
                    LocalDate.parse("2027-12-31"),
                    Set.of(LocalDate.parse("2026-05-01")));
        });
    }

    public int consultas() {
        return consultas;
    }
}
