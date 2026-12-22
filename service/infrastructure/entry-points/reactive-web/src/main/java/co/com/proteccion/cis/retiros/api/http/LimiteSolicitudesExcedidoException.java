package co.com.proteccion.cis.retiros.api.http;

import java.time.Duration;

/** El cliente superó el límite de su ventana (ADR-0005); {@code reintentarEn} alimenta {@code Retry-After}. */
public class LimiteSolicitudesExcedidoException extends RuntimeException {

    private final transient Duration reintentarEn;

    public LimiteSolicitudesExcedidoException(Duration reintentarEn) {
        super("Límite de solicitudes excedido");
        this.reintentarEn = reintentarEn;
    }

    public Duration reintentarEn() {
        return reintentarEn;
    }
}
