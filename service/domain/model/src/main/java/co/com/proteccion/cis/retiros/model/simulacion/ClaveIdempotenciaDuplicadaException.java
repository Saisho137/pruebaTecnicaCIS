package co.com.proteccion.cis.retiros.model.simulacion;

/**
 * RN-12: otra solicitud guardó primero una simulación con la misma clave. La emite el gateway de comando al violar la
 * restricción única; el caso de uso la recupera releyendo la ganadora.
 */
public class ClaveIdempotenciaDuplicadaException extends RuntimeException {

    public ClaveIdempotenciaDuplicadaException() {
        super("Ya existe una simulación con esa clave de idempotencia");
    }
}
