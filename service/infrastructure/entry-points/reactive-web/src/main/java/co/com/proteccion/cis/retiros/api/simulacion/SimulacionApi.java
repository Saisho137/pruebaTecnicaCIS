package co.com.proteccion.cis.retiros.api.simulacion;

/** Ruta del recurso y cabeceras propias, compartidas por los dos controladores (spec §1, RN-12). */
public final class SimulacionApi {

    public static final String BASE = "/api/v1/retiros-parciales/simulaciones";
    public static final String IDEMPOTENCY_KEY = "Idempotency-Key";
    public static final String IDEMPOTENT_REPLAYED = "Idempotent-Replayed";

    private SimulacionApi() {}
}
