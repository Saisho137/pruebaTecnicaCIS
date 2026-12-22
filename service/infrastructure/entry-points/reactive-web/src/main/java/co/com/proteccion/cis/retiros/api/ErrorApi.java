package co.com.proteccion.cis.retiros.api;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

/** Errores de la API con su estado HTTP, código y descripción (spec §3.3). */
public enum ErrorApi {
    VALIDACION(HttpStatus.BAD_REQUEST, "SOLICITUD_INVALIDA", "La solicitud tiene campos inválidos"),
    ILEGIBLE(HttpStatus.BAD_REQUEST, "SOLICITUD_INVALIDA", "La solicitud no se puede leer"),
    SIMULACION_NO_ENCONTRADA(HttpStatus.NOT_FOUND, "R99", "La simulación no existe"),
    RECURSO_NO_ENCONTRADO(HttpStatus.NOT_FOUND, "RECURSO_NO_ENCONTRADO", "El recurso no existe"),
    METODO_NO_PERMITIDO(
            HttpStatus.METHOD_NOT_ALLOWED, "METODO_NO_PERMITIDO", "El método no está permitido en este recurso"),
    NO_ACEPTABLE(HttpStatus.NOT_ACCEPTABLE, "SOLICITUD_INVALIDA", "El tipo de respuesta pedido no está disponible"),
    DEMASIADO_GRANDE(
            HttpStatus.PAYLOAD_TOO_LARGE, "SOLICITUD_DEMASIADO_GRANDE", "La solicitud supera el tamaño máximo"),
    TIPO_NO_SOPORTADO(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "TIPO_NO_SOPORTADO", "El tipo de contenido no está soportado"),
    CLAVE_IDEMPOTENCIA_REUTILIZADA(
            HttpStatus.UNPROCESSABLE_ENTITY,
            "CLAVE_IDEMPOTENCIA_REUTILIZADA",
            "La clave de idempotencia ya se usó con otra solicitud"),
    CALENDARIO_NO_DISPONIBLE(
            HttpStatus.UNPROCESSABLE_ENTITY,
            "CALENDARIO_NO_DISPONIBLE",
            "No hay calendario de festivos para valorar en esa fecha"),
    LIMITE_SOLICITUDES_EXCEDIDO(
            HttpStatus.TOO_MANY_REQUESTS,
            "LIMITE_SOLICITUDES_EXCEDIDO",
            "Se superó el límite de solicitudes; reintente después"),
    ERROR_INTERNO(HttpStatus.INTERNAL_SERVER_ERROR, "ERROR_INTERNO", "Error interno");

    private final HttpStatus estado;
    private final String codigo;
    private final String descripcion;

    ErrorApi(HttpStatus estado, String codigo, String descripcion) {
        this.estado = estado;
        this.codigo = codigo;
        this.descripcion = descripcion;
    }

    /**
     * Error para un estado que decidió el framework (ruta inexistente, método, tipo de contenido…). Nunca devuelve un
     * error de negocio como R99: esos los emite solo el advice a partir de excepciones del dominio.
     */
    public static ErrorApi porEstado(HttpStatusCode estado) {
        return switch (estado.value()) {
            case 404 -> RECURSO_NO_ENCONTRADO;
            case 405 -> METODO_NO_PERMITIDO;
            case 406 -> NO_ACEPTABLE;
            case 413 -> DEMASIADO_GRANDE;
            case 415 -> TIPO_NO_SOPORTADO;
            case 429 -> LIMITE_SOLICITUDES_EXCEDIDO;
            default -> estado.is4xxClientError() ? ILEGIBLE : ERROR_INTERNO;
        };
    }

    public HttpStatus estado() {
        return estado;
    }

    public String codigo() {
        return codigo;
    }

    public String descripcion() {
        return descripcion;
    }
}
