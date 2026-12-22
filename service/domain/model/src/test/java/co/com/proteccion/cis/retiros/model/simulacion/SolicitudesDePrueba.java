package co.com.proteccion.cis.retiros.model.simulacion;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Object Mother: parte de una solicitud válida del Gherkin y cada prueba cambia solo su campo. */
final class SolicitudesDePrueba {

    private LocalDate fechaRadicacion = LocalDate.parse("2025-02-08");
    private String motivo = "VI";
    private LocalDate fechaAfiliacion = LocalDate.parse("2006-11-12");
    private BigDecimal saldoDisponible = new BigDecimal("22212395.12");
    private BigDecimal valorEmbargos = new BigDecimal("8591500.05");
    private BigDecimal valorMatricula = BigDecimal.ZERO;
    private BigDecimal montoSolicitado = new BigDecimal("1300000");

    private SolicitudesDePrueba() {}

    /** Escenario "Aprobación total por vivienda (RN-08)". */
    static SolicitudesDePrueba viviendaValida() {
        return new SolicitudesDePrueba();
    }

    /** Escenario "Educación topada por la matrícula (RN-07, RN-09)". */
    static SolicitudesDePrueba educacionValida() {
        return new SolicitudesDePrueba()
                .conMotivo("ED")
                .conFechaRadicacion("2025-11-26")
                .conFechaAfiliacion("2018-02-15")
                .conSaldo("80326654.62")
                .conEmbargos("23497585.40")
                .conMatricula("9490000")
                .conMonto("39522000");
    }

    SolicitudesDePrueba conFechaRadicacion(String fecha) {
        this.fechaRadicacion = LocalDate.parse(fecha);
        return this;
    }

    SolicitudesDePrueba conMotivo(String motivo) {
        this.motivo = motivo;
        return this;
    }

    SolicitudesDePrueba conFechaAfiliacion(String fecha) {
        this.fechaAfiliacion = LocalDate.parse(fecha);
        return this;
    }

    SolicitudesDePrueba conSaldo(String saldo) {
        this.saldoDisponible = new BigDecimal(saldo);
        return this;
    }

    SolicitudesDePrueba conEmbargos(String embargos) {
        this.valorEmbargos = new BigDecimal(embargos);
        return this;
    }

    SolicitudesDePrueba conMatricula(String matricula) {
        this.valorMatricula = new BigDecimal(matricula);
        return this;
    }

    SolicitudesDePrueba conMonto(String monto) {
        this.montoSolicitado = new BigDecimal(monto);
        return this;
    }

    SolicitudRetiro construir() {
        return new SolicitudRetiro(
                fechaRadicacion,
                motivo,
                fechaAfiliacion,
                saldoDisponible,
                valorEmbargos,
                valorMatricula,
                montoSolicitado);
    }
}
