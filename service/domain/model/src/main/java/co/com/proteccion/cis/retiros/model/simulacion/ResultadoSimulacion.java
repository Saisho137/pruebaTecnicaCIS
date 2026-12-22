package co.com.proteccion.cis.retiros.model.simulacion;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/** Salida de la política (spec §3.2). En los rechazos, monto 0 y fecha nula (RN-10). */
public record ResultadoSimulacion(CodigoResultado codigo, BigDecimal montoAprobado, LocalDate fechaValoracion) {

    public ResultadoSimulacion {
        Objects.requireNonNull(codigo, "codigo");
        Objects.requireNonNull(montoAprobado, "montoAprobado");
    }

    public static ResultadoSimulacion rechazo(CodigoResultado codigo) {
        return new ResultadoSimulacion(codigo, BigDecimal.ZERO, null);
    }
}
