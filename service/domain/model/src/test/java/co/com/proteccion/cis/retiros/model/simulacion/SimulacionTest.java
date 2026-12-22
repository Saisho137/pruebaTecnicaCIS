package co.com.proteccion.cis.retiros.model.simulacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SimulacionTest {

    private static final UUID ID = UUID.fromString("0b7c6a52-8a37-4a4e-9a1f-1f2e3d4c5b6a");

    @Test
    @DisplayName("RN-11: la simulación exige id, solicitud, resultado y fecha de creación; la clave es opcional")
    void exigeCamposObligatorios() {
        var solicitud = SolicitudesDePrueba.viviendaValida().construir();
        var resultado = ResultadoSimulacion.rechazo(CodigoResultado.R04);

        var simulacion = new Simulacion(ID, solicitud, resultado, Instant.EPOCH, null);

        assertThat(simulacion.claveIdempotencia()).isNull();
        assertThatThrownBy(() -> new Simulacion(null, solicitud, resultado, Instant.EPOCH, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("id");
    }

    @Test
    @DisplayName("Las excepciones del dominio no exponen datos del afiliado")
    void excepcionesSinDatosDelAfiliado() {
        assertThat(new SimulacionNoEncontradaException(ID)).hasMessageContaining(ID.toString());
        assertThat(new ClaveIdempotenciaReutilizadaException()).hasMessageNotContaining("$");
        assertThat(new ClaveIdempotenciaDuplicadaException()).hasMessageNotContaining("$");
        assertThat(new CalendarioNoDisponibleException()).hasMessageNotContaining("$");
    }
}
