package co.com.proteccion.cis.retiros.model.simulacion;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.Objects;

/**
 * Entrada de la simulación tal como llega (spec §3.1). El motivo es texto porque uno desconocido es R01, no un error
 * de validación.
 */
public record SolicitudRetiro(
        LocalDate fechaRadicacion,
        String motivo,
        LocalDate fechaAfiliacion,
        BigDecimal saldoDisponible,
        BigDecimal valorEmbargos,
        BigDecimal valorMatricula,
        BigDecimal montoSolicitado) {

    public SolicitudRetiro {
        Objects.requireNonNull(fechaRadicacion, "fechaRadicacion");
        Objects.requireNonNull(motivo, "motivo");
        Objects.requireNonNull(fechaAfiliacion, "fechaAfiliacion");
        Objects.requireNonNull(saldoDisponible, "saldoDisponible");
        Objects.requireNonNull(valorEmbargos, "valorEmbargos");
        Objects.requireNonNull(valorMatricula, "valorMatricula");
        Objects.requireNonNull(montoSolicitado, "montoSolicitado");
    }

    /**
     * RN-12: SHA-256 en hexadecimal de la solicitud normalizada. Los montos van sin ceros a la derecha, así que
     * {@code 1000} y {@code 1000.00} son la misma solicitud.
     */
    public String huella() {
        var canonica = String.join(
                "|",
                fechaRadicacion.toString(),
                motivo,
                fechaAfiliacion.toString(),
                normalizar(saldoDisponible),
                normalizar(valorEmbargos),
                normalizar(valorMatricula),
                normalizar(montoSolicitado));
        return HexFormat.of().formatHex(sha256().digest(canonica.getBytes(StandardCharsets.UTF_8)));
    }

    private static String normalizar(BigDecimal valor) {
        return valor.stripTrailingZeros().toPlainString();
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("La JVM no ofrece SHA-256", e);
        }
    }
}
