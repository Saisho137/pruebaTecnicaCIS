package co.com.proteccion.cis.retiros.api.simulacion;

import co.com.proteccion.cis.retiros.api.RespuestaApi;
import co.com.proteccion.cis.retiros.model.simulacion.Simulacion;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** {@code datos} del envelope en el comando y la consulta (spec §3.2). El modelo de dominio no se serializa. */
public record SimulacionResponse(
        UUID id,
        LocalDate fechaRadicacion,
        String motivo,
        LocalDate fechaAfiliacion,
        BigDecimal saldoDisponible,
        BigDecimal valorEmbargos,
        BigDecimal valorMatricula,
        BigDecimal montoSolicitado,
        BigDecimal montoAprobado,
        LocalDate fechaValoracion,
        Instant fechaCreacion) {

    static SimulacionResponse de(Simulacion simulacion) {
        var solicitud = simulacion.solicitud();
        var resultado = simulacion.resultado();
        return new SimulacionResponse(
                simulacion.id(),
                solicitud.fechaRadicacion(),
                solicitud.motivo(),
                solicitud.fechaAfiliacion(),
                solicitud.saldoDisponible(),
                solicitud.valorEmbargos(),
                solicitud.valorMatricula(),
                solicitud.montoSolicitado(),
                resultado.montoAprobado(),
                resultado.fechaValoracion(),
                simulacion.fechaCreacion());
    }

    /** Envelope con el resultado de la simulación como código y descripción (A00–R04). */
    static RespuestaApi<SimulacionResponse> envelope(Simulacion simulacion) {
        var codigo = simulacion.resultado().codigo();
        return RespuestaApi.exito(codigo.name(), codigo.descripcion(), de(simulacion));
    }
}
