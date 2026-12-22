package co.com.proteccion.cis.retiros.usecase.fakes;

import co.com.proteccion.cis.retiros.model.simulacion.SolicitudRetiro;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Solicitudes del Gherkin (spec §9) para los casos de uso. */
public final class Solicitudes {

    private Solicitudes() {}

    /** "Aprobación total por vivienda (RN-08)": A00 por 1300000, valorada el 2025-02-08. */
    public static SolicitudRetiro viviendaAprobable() {
        return vivienda("2025-02-08", "1300000");
    }

    public static SolicitudRetiro vivienda(String fechaRadicacion, String monto) {
        return new SolicitudRetiro(
                LocalDate.parse(fechaRadicacion),
                "VI",
                LocalDate.parse("2006-11-12"),
                new BigDecimal("22212395.12"),
                new BigDecimal("8591500.05"),
                BigDecimal.ZERO,
                new BigDecimal(monto));
    }
}
