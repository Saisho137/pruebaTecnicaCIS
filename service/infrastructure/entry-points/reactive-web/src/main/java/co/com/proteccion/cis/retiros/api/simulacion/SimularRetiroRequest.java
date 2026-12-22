package co.com.proteccion.cis.retiros.api.simulacion;

import co.com.proteccion.cis.retiros.model.simulacion.SolicitudRetiro;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/**
 * Entrada del comando con los límites del DDS (spec §3.1). Un motivo distinto de VI y ED es R01 y un monto ≤ 0 es
 * R04: no son errores de validación.
 */
public record SimularRetiroRequest(
        @NotNull(message = "es obligatorio") @FechaIso LocalDate fechaRadicacion,

        @NotNull(message = "es obligatorio")
        @Pattern(regexp = "^[A-Z]{2}$", message = "debe tener dos letras mayúsculas")
        String motivo,

        @NotNull(message = "es obligatorio") @FechaIso LocalDate fechaAfiliacion,

        @NotNull(message = "es obligatorio")
        @DecimalMin(value = "0", message = "no puede ser negativo")
        @Digits(integer = 13, fraction = 2, message = "admite hasta 13 enteros y 2 decimales")
        BigDecimal saldoDisponible,

        @NotNull(message = "es obligatorio")
        @DecimalMin(value = "0", message = "no puede ser negativo")
        @Digits(integer = 13, fraction = 2, message = "admite hasta 13 enteros y 2 decimales")
        BigDecimal valorEmbargos,

        @NotNull(message = "es obligatorio")
        @DecimalMin(value = "0", message = "no puede ser negativo")
        @Digits(integer = 13, fraction = 0, message = "admite hasta 13 dígitos sin decimales")
        BigDecimal valorMatricula,

        @NotNull(message = "es obligatorio")
        @Digits(integer = 13, fraction = 0, message = "admite hasta 13 dígitos sin decimales")
        BigDecimal montoSolicitado) {

    /**
     * Ya validada, lleva cada monto a la escala del DDS (15P 2 o 13P 0). El cambio es exacto, así que la respuesta
     * del comando y la de la consulta muestran los mismos valores.
     */
    public SolicitudRetiro aDominio() {
        return new SolicitudRetiro(
                fechaRadicacion,
                motivo,
                fechaAfiliacion,
                saldoDisponible.setScale(2, RoundingMode.UNNECESSARY),
                valorEmbargos.setScale(2, RoundingMode.UNNECESSARY),
                valorMatricula.setScale(0, RoundingMode.UNNECESSARY),
                montoSolicitado.setScale(0, RoundingMode.UNNECESSARY));
    }
}
