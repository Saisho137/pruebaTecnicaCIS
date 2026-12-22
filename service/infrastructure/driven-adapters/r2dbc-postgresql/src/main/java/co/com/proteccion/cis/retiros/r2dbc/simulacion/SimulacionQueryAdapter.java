package co.com.proteccion.cis.retiros.r2dbc.simulacion;

import co.com.proteccion.cis.retiros.model.simulacion.Simulacion;
import co.com.proteccion.cis.retiros.model.simulacion.gateways.SimulacionQueryGateway;
import java.util.UUID;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

/** Lado de lectura (ADR-0003): solo SELECT por id; vacío si no existe. */
@Repository
public class SimulacionQueryAdapter implements SimulacionQueryGateway {

    private static final String POR_ID = SimulacionFilas.SELECT + " WHERE id = :id";

    private final DatabaseClient db;

    public SimulacionQueryAdapter(DatabaseClient db) {
        this.db = db;
    }

    @Override
    public Mono<Simulacion> buscarPorId(UUID id) {
        return db.sql(POR_ID)
                .bind("id", id)
                .map((fila, metadatos) -> SimulacionFilas.aSimulacion(fila))
                .one();
    }
}
