package co.com.proteccion.cis.retiros.r2dbc.simulacion;

import co.com.proteccion.cis.retiros.model.simulacion.ClaveIdempotenciaDuplicadaException;
import co.com.proteccion.cis.retiros.model.simulacion.Simulacion;
import co.com.proteccion.cis.retiros.model.simulacion.gateways.SimulacionCommandGateway;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.r2dbc.core.DatabaseClient.GenericExecuteSpec;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

/** Lado de escritura (ADR-0003): solo inserta; todo valor entra por parámetro enlazado. */
@Repository
public class SimulacionCommandAdapter implements SimulacionCommandGateway {

    private static final String INSERT = """
            INSERT INTO simulacion (id, fecha_radicacion, motivo, fecha_afiliacion, saldo_disponible, valor_embargos,
                                    valor_matricula, monto_solicitado, codigo_resultado, monto_aprobado,
                                    fecha_valoracion, fecha_creacion, clave_idempotencia)
            VALUES (:id, :fechaRadicacion, :motivo, :fechaAfiliacion, :saldoDisponible, :valorEmbargos,
                    :valorMatricula, :montoSolicitado, :codigoResultado, :montoAprobado,
                    :fechaValoracion, :fechaCreacion, :claveIdempotencia)
            """;

    private static final String POR_CLAVE = SimulacionFilas.SELECT + " WHERE clave_idempotencia = :claveIdempotencia";

    private final DatabaseClient db;

    public SimulacionCommandAdapter(DatabaseClient db) {
        this.db = db;
    }

    @Override
    public Mono<Void> guardar(Simulacion simulacion) {
        var solicitud = simulacion.solicitud();
        var resultado = simulacion.resultado();
        GenericExecuteSpec spec = db.sql(INSERT)
                .bind("id", simulacion.id())
                .bind("fechaRadicacion", solicitud.fechaRadicacion())
                .bind("motivo", solicitud.motivo())
                .bind("fechaAfiliacion", solicitud.fechaAfiliacion())
                .bind("saldoDisponible", solicitud.saldoDisponible())
                .bind("valorEmbargos", solicitud.valorEmbargos())
                .bind("valorMatricula", solicitud.valorMatricula())
                .bind("montoSolicitado", solicitud.montoSolicitado())
                .bind("codigoResultado", resultado.codigo().name())
                .bind("montoAprobado", resultado.montoAprobado())
                .bind("fechaCreacion", OffsetDateTime.ofInstant(simulacion.fechaCreacion(), ZoneOffset.UTC));
        spec = enlazarOpcional(spec, "fechaValoracion", resultado.fechaValoracion(), LocalDate.class);
        spec = enlazarOpcional(spec, "claveIdempotencia", simulacion.claveIdempotencia(), UUID.class);
        return spec.then()
                .onErrorMap(
                        e -> e instanceof DuplicateKeyException && simulacion.claveIdempotencia() != null,
                        e -> new ClaveIdempotenciaDuplicadaException());
    }

    @Override
    public Mono<Simulacion> buscarPorClaveIdempotencia(UUID claveIdempotencia) {
        return db.sql(POR_CLAVE)
                .bind("claveIdempotencia", claveIdempotencia)
                .map((fila, metadatos) -> SimulacionFilas.aSimulacion(fila))
                .one();
    }

    /** {@code bind} con null lanza excepción: un valor opcional va con {@code bindNull}. */
    private static <T> GenericExecuteSpec enlazarOpcional(
            GenericExecuteSpec spec, String nombre, T valor, Class<T> tipo) {
        return valor == null ? spec.bindNull(nombre, tipo) : spec.bind(nombre, valor);
    }
}
