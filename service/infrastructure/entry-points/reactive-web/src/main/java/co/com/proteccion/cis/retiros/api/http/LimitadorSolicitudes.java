package co.com.proteccion.cis.retiros.api.http;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Contador en memoria con ventana fija por cliente (ADR-0005). El almacenamiento está acotado a {@code maxClientes}
 * y las entradas expiran, así que no puede agotar la memoria. Es por instancia y se reinicia al arrancar.
 */
public class LimitadorSolicitudes {

    private final LimiteSolicitudesProperties limites;
    private final Clock clock;
    private final Cache<String, Ventana> ventanas;

    public LimitadorSolicitudes(LimiteSolicitudesProperties limites, Clock clock) {
        this.limites = limites;
        this.clock = clock;
        this.ventanas = Caffeine.newBuilder()
                .maximumSize(limites.maxClientes())
                .expireAfterWrite(limites.ventana().multipliedBy(2))
                .build();
    }

    /** Registra una solicitud del cliente: vacío si cabe en su ventana, o el tiempo que debe esperar. */
    public Optional<Duration> consumir(String cliente) {
        var ahora = clock.instant();
        var ventana = ventanas.asMap()
                .compute(
                        cliente,
                        (clave, actual) -> actual == null || actual.vencida(ahora, limites.ventana())
                                ? new Ventana(ahora, 1)
                                : actual.sumar());
        if (ventana.usadas() <= limites.porVentana()) {
            return Optional.empty();
        }
        return Optional.of(Duration.between(ahora, ventana.inicio().plus(limites.ventana())));
    }

    private record Ventana(Instant inicio, int usadas) {

        boolean vencida(Instant ahora, Duration duracion) {
            return !ahora.isBefore(inicio.plus(duracion));
        }

        Ventana sumar() {
            return new Ventana(inicio, usadas + 1);
        }
    }
}
