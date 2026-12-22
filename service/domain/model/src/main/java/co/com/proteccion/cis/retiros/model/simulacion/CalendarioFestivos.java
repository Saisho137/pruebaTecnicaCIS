package co.com.proteccion.cis.retiros.model.simulacion;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Set;

/**
 * Calendario de festivos con su cobertura (RN-09, D-01). Fuera de la cobertura no asume que no hay festivos: falla con
 * {@link CalendarioNoDisponibleException}, porque ese fue el defecto del legado (C-03, DT-02).
 */
public final class CalendarioFestivos {

    private final LocalDate desde;
    private final LocalDate hasta;
    private final Set<LocalDate> festivos;

    public CalendarioFestivos(LocalDate desde, LocalDate hasta, Set<LocalDate> festivos) {
        this.desde = Objects.requireNonNull(desde, "desde");
        this.hasta = Objects.requireNonNull(hasta, "hasta");
        if (desde.isAfter(hasta)) {
            throw new IllegalArgumentException("La cobertura del calendario está invertida");
        }
        this.festivos = Set.copyOf(festivos);
    }

    /** Primer día después de {@code fecha} que no es sábado, domingo ni festivo. */
    public LocalDate siguienteDiaHabil(LocalDate fecha) {
        var dia = fecha.plusDays(1);
        while (!esHabil(dia)) {
            dia = dia.plusDays(1);
        }
        return dia;
    }

    private boolean esHabil(LocalDate dia) {
        if (dia.isBefore(desde) || dia.isAfter(hasta)) {
            throw new CalendarioNoDisponibleException();
        }
        var diaSemana = dia.getDayOfWeek();
        return diaSemana != DayOfWeek.SATURDAY && diaSemana != DayOfWeek.SUNDAY && !festivos.contains(dia);
    }
}
