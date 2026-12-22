package co.com.proteccion.cis.retiros.r2dbc.simulacion;

import co.com.proteccion.cis.retiros.model.simulacion.CodigoResultado;
import co.com.proteccion.cis.retiros.model.simulacion.ResultadoSimulacion;
import co.com.proteccion.cis.retiros.model.simulacion.Simulacion;
import co.com.proteccion.cis.retiros.model.simulacion.SolicitudRetiro;
import io.r2dbc.spi.Row;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Mapeo fila ↔ dominio de la tabla {@code simulacion}, compartido por los dos lados de CQRS. */
final class SimulacionFilas {

    static final String SELECT = """
            SELECT id, fecha_radicacion, motivo, fecha_afiliacion, saldo_disponible, valor_embargos,
                   valor_matricula, monto_solicitado, codigo_resultado, monto_aprobado, fecha_valoracion,
                   fecha_creacion, clave_idempotencia
              FROM simulacion
            """;

    private SimulacionFilas() {}

    static Simulacion aSimulacion(Row fila) {
        var solicitud = new SolicitudRetiro(
                fila.get("fecha_radicacion", LocalDate.class),
                fila.get("motivo", String.class),
                fila.get("fecha_afiliacion", LocalDate.class),
                fila.get("saldo_disponible", BigDecimal.class),
                fila.get("valor_embargos", BigDecimal.class),
                fila.get("valor_matricula", BigDecimal.class),
                fila.get("monto_solicitado", BigDecimal.class));
        var resultado = new ResultadoSimulacion(
                CodigoResultado.valueOf(fila.get("codigo_resultado", String.class)),
                fila.get("monto_aprobado", BigDecimal.class),
                fila.get("fecha_valoracion", LocalDate.class));
        return new Simulacion(
                fila.get("id", UUID.class),
                solicitud,
                resultado,
                fila.get("fecha_creacion", OffsetDateTime.class).toInstant(),
                fila.get("clave_idempotencia", UUID.class));
    }
}
