package co.com.proteccion.cis.retiros.api;

import co.com.proteccion.cis.retiros.api.RespuestaApi.ErrorCampo;
import co.com.proteccion.cis.retiros.api.http.LimiteSolicitudesExcedidoException;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;

/** Única fábrica de respuestas de error: la usan el advice y el manejador de respaldo (ADR-0004). */
public final class RespuestasError {

    private RespuestasError() {}

    public static ResponseEntity<RespuestaApi<Void>> de(ErrorApi error) {
        return de(error, List.of());
    }

    public static ResponseEntity<RespuestaApi<Void>> de(ErrorApi error, List<ErrorCampo> errores) {
        return ResponseEntity.status(error.estado()).body(RespuestaApi.error(error, errores));
    }

    public static ResponseEntity<RespuestaApi<Void>> limiteExcedido(LimiteSolicitudesExcedidoException ex) {
        return ResponseEntity.status(ErrorApi.LIMITE_SOLICITUDES_EXCEDIDO.estado())
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(segundos(ex)))
                .body(RespuestaApi.error(ErrorApi.LIMITE_SOLICITUDES_EXCEDIDO, List.of()));
    }

    private static long segundos(LimiteSolicitudesExcedidoException ex) {
        var redondeado = ex.reintentarEn().plusMillis(999).toSeconds();
        return Math.max(1, redondeado);
    }
}
