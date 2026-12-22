package co.com.proteccion.cis.retiros.api.http;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LimitadorSolicitudesTest {

    private final RelojManual reloj = new RelojManual(Instant.parse("2025-02-08T15:00:00Z"));
    private final LimitadorSolicitudes limitador =
            new LimitadorSolicitudes(new LimiteSolicitudesProperties(2, Duration.ofMinutes(1), 100), reloj);

    @Test
    @DisplayName("ADR-0005: permite hasta el límite y después indica cuánto esperar")
    void limitaPorVentana() {
        assertThat(limitador.consumir("10.0.0.1")).isEmpty();
        reloj.avanzar(Duration.ofSeconds(20));
        assertThat(limitador.consumir("10.0.0.1")).isEmpty();

        assertThat(limitador.consumir("10.0.0.1")).contains(Duration.ofSeconds(40));
    }

    @Test
    @DisplayName("ADR-0005: cada cliente tiene su propio contador")
    void porCliente() {
        limitador.consumir("10.0.0.1");
        limitador.consumir("10.0.0.1");

        assertThat(limitador.consumir("10.0.0.2")).isEmpty();
    }

    @Test
    @DisplayName("ADR-0005: la ventana vencida se reinicia")
    void reiniciaLaVentana() {
        limitador.consumir("10.0.0.1");
        limitador.consumir("10.0.0.1");
        reloj.avanzar(Duration.ofMinutes(1));

        assertThat(limitador.consumir("10.0.0.1")).isEmpty();
    }

    private static final class RelojManual extends Clock {

        private Instant ahora;

        RelojManual(Instant inicio) {
            this.ahora = inicio;
        }

        void avanzar(Duration duracion) {
            ahora = ahora.plus(duracion);
        }

        @Override
        public Instant instant() {
            return ahora;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zona) {
            return this;
        }
    }
}
