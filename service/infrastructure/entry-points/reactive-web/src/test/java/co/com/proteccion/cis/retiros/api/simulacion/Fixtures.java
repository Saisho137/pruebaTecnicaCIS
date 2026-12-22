package co.com.proteccion.cis.retiros.api.simulacion;

import co.com.proteccion.cis.retiros.model.simulacion.CodigoResultado;
import co.com.proteccion.cis.retiros.model.simulacion.ResultadoSimulacion;
import co.com.proteccion.cis.retiros.model.simulacion.Simulacion;
import co.com.proteccion.cis.retiros.model.simulacion.SolicitudRetiro;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Datos sintéticos del Gherkin "Aprobación total por vivienda (RN-08)". */
final class Fixtures {

    static final UUID ID = UUID.fromString("5f0c2b1e-3d4a-4b5c-8d6e-7f8091a2b3c4");
    static final UUID CLAVE = UUID.fromString("7b1e4c52-0f3a-4d4e-9a49-2f1d6c8e5a10");

    static final String CUERPO_VALIDO = """
            {"fechaRadicacion":"2025-02-08","motivo":"VI","fechaAfiliacion":"2006-11-12",
             "saldoDisponible":22212395.12,"valorEmbargos":8591500.05,"valorMatricula":0,
             "montoSolicitado":1300000}
            """;

    private Fixtures() {}

    static SolicitudRetiro solicitud() {
        return new SolicitudRetiro(
                LocalDate.parse("2025-02-08"),
                "VI",
                LocalDate.parse("2006-11-12"),
                new BigDecimal("22212395.12"),
                new BigDecimal("8591500.05"),
                new BigDecimal("0"),
                new BigDecimal("1300000"));
    }

    static Simulacion aprobada() {
        return new Simulacion(
                ID,
                solicitud(),
                new ResultadoSimulacion(CodigoResultado.A00, new BigDecimal("1300000"), LocalDate.parse("2025-02-08")),
                Instant.parse("2025-02-08T15:00:00Z"),
                null);
    }

    static Simulacion rechazada(CodigoResultado codigo) {
        return new Simulacion(
                ID, solicitud(), ResultadoSimulacion.rechazo(codigo), Instant.parse("2025-02-08T15:00:00Z"), null);
    }
}
