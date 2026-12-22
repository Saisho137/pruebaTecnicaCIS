package co.com.proteccion.cis.retiros.api;

import java.util.List;

/**
 * Envelope de toda respuesta, exitosa o de error (spec §3.2, ADR-0004). {@code datos} es null en los errores y
 * {@code errores} solo trae elementos en los 400 de validación.
 */
public record RespuestaApi<T>(String codigo, String descripcion, T datos, List<ErrorCampo> errores) {

    public RespuestaApi {
        errores = List.copyOf(errores);
    }

    public static <T> RespuestaApi<T> exito(String codigo, String descripcion, T datos) {
        return new RespuestaApi<>(codigo, descripcion, datos, List.of());
    }

    public static RespuestaApi<Void> error(ErrorApi error, List<ErrorCampo> errores) {
        return new RespuestaApi<>(error.codigo(), error.descripcion(), null, errores);
    }

    /** Campo inválido y el mensaje de su regla, sin el valor rechazado. */
    public record ErrorCampo(String campo, String mensaje) {}
}
