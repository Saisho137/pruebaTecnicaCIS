package co.com.proteccion.cis.retiros.model.simulacion;

/** RN-12: la clave de idempotencia ya se usó con otra solicitud (422). */
public class ClaveIdempotenciaReutilizadaException extends RuntimeException {

    public ClaveIdempotenciaReutilizadaException() {
        super("La clave de idempotencia ya se usó con otra solicitud");
    }
}
