package co.com.proteccion.cis.retiros.model.simulacion;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Set;
import java.util.stream.Collectors;

/** Calendario real de docs/festivos-colombia-2025-2027.csv, por la ruta que pasa Maven (festivos.csv). */
final class CalendariosDePrueba {

    private static final CalendarioFestivos COLOMBIA_2025_2027 = cargar();

    private CalendariosDePrueba() {}

    static CalendarioFestivos colombia2025a2027() {
        return COLOMBIA_2025_2027;
    }

    private static CalendarioFestivos cargar() {
        var ruta = Path.of(System.getProperty("festivos.csv"));
        try (var lineas = Files.lines(ruta, StandardCharsets.UTF_8)) {
            Set<LocalDate> festivos = lineas.skip(1)
                    .filter(linea -> !linea.isBlank())
                    .map(linea -> LocalDate.parse(linea.substring(0, linea.indexOf(','))))
                    .collect(Collectors.toSet());
            return new CalendarioFestivos(LocalDate.parse("2025-01-01"), LocalDate.parse("2027-12-31"), festivos);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
