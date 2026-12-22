package co.com.proteccion.cis.retiros.calendario;

import co.com.proteccion.cis.retiros.model.simulacion.CalendarioFestivos;
import co.com.proteccion.cis.retiros.model.simulacion.gateways.CalendarioFestivosGateway;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Calendario de festivos desde {@code docs/festivos-colombia-2025-2027.csv}, que el build copia al classpath. Se lee una
 * sola vez al arrancar (I/O bloqueante fuera de la cadena reactiva). La cobertura son los años completos del archivo
 * (RN-09, DT-02).
 */
@Component
public class CalendarioFestivosCsvAdapter implements CalendarioFestivosGateway {

    static final String RECURSO = "/festivos-colombia-2025-2027.csv";

    private final CalendarioFestivos calendario;

    public CalendarioFestivosCsvAdapter() {
        this(RECURSO);
    }

    CalendarioFestivosCsvAdapter(String recurso) {
        this.calendario = cargar(recurso);
    }

    @Override
    public Mono<CalendarioFestivos> obtener() {
        return Mono.just(calendario);
    }

    CalendarioFestivos calendario() {
        return calendario;
    }

    private static CalendarioFestivos cargar(String recurso) {
        var festivos = leerFechas(recurso);
        if (festivos.isEmpty()) {
            throw new IllegalStateException("El calendario de festivos está vacío: " + recurso);
        }
        var primera = festivos.stream().min(Comparator.naturalOrder()).orElseThrow();
        var ultima = festivos.stream().max(Comparator.naturalOrder()).orElseThrow();
        return new CalendarioFestivos(
                LocalDate.of(primera.getYear(), 1, 1), LocalDate.of(ultima.getYear(), 12, 31), Set.copyOf(festivos));
    }

    private static List<LocalDate> leerFechas(String recurso) {
        var entrada = CalendarioFestivosCsvAdapter.class.getResourceAsStream(recurso);
        if (Objects.isNull(entrada)) {
            throw new IllegalStateException("No se encontró el calendario de festivos: " + recurso);
        }
        try (var lector = new BufferedReader(new InputStreamReader(entrada, StandardCharsets.UTF_8))) {
            return lector.lines()
                    .skip(1)
                    .filter(linea -> !linea.isBlank())
                    .map(CalendarioFestivosCsvAdapter::fecha)
                    .toList();
        } catch (IOException | DateTimeParseException e) {
            throw new IllegalStateException("No se pudo leer el calendario de festivos: " + recurso, e);
        }
    }

    private static LocalDate fecha(String linea) {
        var coma = linea.indexOf(',');
        return LocalDate.parse(
                coma < 0 ? linea.strip() : linea.substring(0, coma).strip());
    }
}
