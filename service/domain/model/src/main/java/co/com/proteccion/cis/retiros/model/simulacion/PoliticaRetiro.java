package co.com.proteccion.cis.retiros.model.simulacion;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Reglas de RETCES01 (spec §4), pura y síncrona. Orden de evaluación RN-02 → RN-03 → RN-04 → RN-06: la primera regla
 * que falla decide.
 */
public final class PoliticaRetiro {

    static final BigDecimal PORCENTAJE_MAXIMO = new BigDecimal("0.90");
    static final int ANTIGUEDAD_MINIMA_MESES = 12;
    static final int DIA_CORTE_VALORACION = 25;

    public ResultadoSimulacion evaluar(SolicitudRetiro solicitud, CalendarioFestivos calendario) {
        if (solicitud.montoSolicitado().signum() <= 0) {
            return ResultadoSimulacion.rechazo(CodigoResultado.R04); // RN-02
        }
        return Motivo.desde(solicitud.motivo())
                .map(motivo -> rechazo(solicitud, motivo).orElseGet(() -> aprobar(solicitud, motivo, calendario)))
                .orElseGet(() -> ResultadoSimulacion.rechazo(CodigoResultado.R01)); // RN-03
    }

    /** Reglas que dependen de un motivo válido, en el orden de la spec: R03 antes que R02. */
    private static Optional<ResultadoSimulacion> rechazo(SolicitudRetiro solicitud, Motivo motivo) {
        if (saldoNeto(solicitud).signum() <= 0) {
            return rechazarCon(CodigoResultado.R03); // RN-04, sin valor absoluto (D-02)
        }
        if (motivo == Motivo.VI && mesesDeAntiguedad(solicitud) < ANTIGUEDAD_MINIMA_MESES) {
            return rechazarCon(CodigoResultado.R02); // RN-06
        }
        return Optional.empty();
    }

    private static ResultadoSimulacion aprobar(
            SolicitudRetiro solicitud, Motivo motivo, CalendarioFestivos calendario) {
        var maximo = saldoNeto(solicitud).multiply(PORCENTAJE_MAXIMO).setScale(0, RoundingMode.DOWN); // RN-05, C-01
        var tope = motivo == Motivo.ED
                ? maximo.min(solicitud.valorMatricula()) // RN-07
                : maximo; // RN-06
        var montoAprobado = solicitud.montoSolicitado().min(tope); // RN-08
        var codigo =
                montoAprobado.compareTo(solicitud.montoSolicitado()) == 0 ? CodigoResultado.A00 : CodigoResultado.A01;
        return new ResultadoSimulacion(codigo, montoAprobado, fechaValoracion(solicitud, calendario));
    }

    private static BigDecimal saldoNeto(SolicitudRetiro solicitud) {
        return solicitud.saldoDisponible().subtract(solicitud.valorEmbargos());
    }

    /** RN-06: meses calendario sin tener en cuenta el día (DT-01). */
    private static long mesesDeAntiguedad(SolicitudRetiro solicitud) {
        var radicacion = solicitud.fechaRadicacion();
        var afiliacion = solicitud.fechaAfiliacion();
        return (radicacion.getYear() - afiliacion.getYear()) * 12L
                + (radicacion.getMonthValue() - afiliacion.getMonthValue());
    }

    /** RN-09: día ≤ 25 valora ese mismo día; si no, el siguiente día hábil del calendario (D-01). */
    private static LocalDate fechaValoracion(SolicitudRetiro solicitud, CalendarioFestivos calendario) {
        var radicacion = solicitud.fechaRadicacion();
        return radicacion.getDayOfMonth() <= DIA_CORTE_VALORACION
                ? radicacion
                : calendario.siguienteDiaHabil(radicacion);
    }

    private static Optional<ResultadoSimulacion> rechazarCon(CodigoResultado codigo) {
        return Optional.of(ResultadoSimulacion.rechazo(codigo)); // RN-10
    }
}
