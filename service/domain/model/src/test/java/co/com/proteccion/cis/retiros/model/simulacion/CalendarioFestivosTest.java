package co.com.proteccion.cis.retiros.model.simulacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CalendarioFestivosTest {

    private final CalendarioFestivos calendario = new CalendarioFestivos(
            LocalDate.parse("2025-01-01"),
            LocalDate.parse("2025-12-31"),
            Set.of(LocalDate.parse("2025-01-06"), LocalDate.parse("2025-12-08")));

    @ParameterizedTest(name = "RN-09: después de {0} → {1}")
    @CsvSource({
        "2025-01-02, 2025-01-03", // jueves → viernes
        "2025-01-03, 2025-01-07", // viernes → salta fin de semana y festivo del lunes
        "2025-12-05, 2025-12-09" // viernes → salta fin de semana y festivo
    })
    @DisplayName("RN-09: siguiente día hábil sin sábados, domingos ni festivos")
    void siguienteDiaHabil(LocalDate fecha, LocalDate esperada) {
        assertThat(calendario.siguienteDiaHabil(fecha)).isEqualTo(esperada);
    }

    @Test
    @DisplayName("RN-09: si la búsqueda sale de la cobertura → CalendarioNoDisponibleException")
    void fueraDeCobertura() {
        assertThatThrownBy(() -> calendario.siguienteDiaHabil(LocalDate.parse("2025-12-31")))
                .isInstanceOf(CalendarioNoDisponibleException.class)
                .hasMessageNotContaining("2025");
    }

    @Test
    @DisplayName("RN-09: una fecha anterior a la cobertura cuyo siguiente día está cubierto se resuelve")
    void entraALaCobertura() {
        assertThat(calendario.siguienteDiaHabil(LocalDate.parse("2024-12-31")))
                .isEqualTo(LocalDate.parse("2025-01-01"));
    }

    @Test
    @DisplayName("El calendario rechaza una cobertura invertida")
    void coberturaInvertida() {
        assertThatThrownBy(() ->
                        new CalendarioFestivos(LocalDate.parse("2026-01-01"), LocalDate.parse("2025-01-01"), Set.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
