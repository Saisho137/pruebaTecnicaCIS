package co.com.proteccion.cis.retiros.api.simulacion;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.time.LocalDate;

/** Valida {@link FechaIso}; un nulo lo resuelve {@code @NotNull}. */
public class FechaIsoValidator implements ConstraintValidator<FechaIso, LocalDate> {

    private static final LocalDate MINIMA = LocalDate.of(1, 1, 1);
    private static final LocalDate MAXIMA = LocalDate.of(9999, 12, 31);

    @Override
    public boolean isValid(LocalDate fecha, ConstraintValidatorContext contexto) {
        return fecha == null || (!fecha.isBefore(MINIMA) && !fecha.isAfter(MAXIMA));
    }
}
