package co.com.proteccion.cis.retiros.model.simulacion;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Simulación guardada e inmutable (RN-11). {@code claveIdempotencia} es nula cuando el cliente no envió
 * {@code Idempotency-Key} (RN-12).
 */
public record Simulacion(
        UUID id,
        SolicitudRetiro solicitud,
        ResultadoSimulacion resultado,
        Instant fechaCreacion,
        UUID claveIdempotencia) {

    public Simulacion {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(solicitud, "solicitud");
        Objects.requireNonNull(resultado, "resultado");
        Objects.requireNonNull(fechaCreacion, "fechaCreacion");
    }
}
