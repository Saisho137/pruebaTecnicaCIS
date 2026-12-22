package co.com.proteccion.cis.retiros.calendario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import co.com.proteccion.cis.retiros.model.simulacion.CalendarioFestivos;
import co.com.proteccion.cis.retiros.model.simulacion.CalendarioNoDisponibleException;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import reactor.test.StepVerifier;

class CalendarioFestivosCsvAdapterTest {

    private final CalendarioFestivos calendario = new CalendarioFestivosCsvAdapter().calendario();

    @ParameterizedTest(name = "RN-09: después de {0} → {1}")
    @CsvSource({
        "2026-04-30, 2026-05-04", // 1 de mayo festivo (D-01, C024)
        "2026-06-26, 2026-06-30", // lunes 29 de junio festivo (C030, C115)
        "2025-06-27, 2025-07-01", // lunes 30 de junio festivo (C109)
        "2026-10-30, 2026-11-03", // lunes 2 de noviembre festivo (C080)
        "2024-12-31, 2025-01-02", // borde inicial: 2025-01-01 festivo
        "2027-12-30, 2027-12-31" // borde final
    })
    @DisplayName("RN-09: carga el CSV del classpath con los festivos de 2025–2027")
    void festivosConocidos(LocalDate fecha, LocalDate esperada) {
        assertThat(calendario.siguienteDiaHabil(fecha)).isEqualTo(esperada);
    }

    @Test
    @DisplayName("RN-09: la cobertura termina el 2027-12-31")
    void finDeCobertura() {
        assertThatThrownBy(() -> calendario.siguienteDiaHabil(LocalDate.parse("2027-12-31")))
                .isInstanceOf(CalendarioNoDisponibleException.class);
    }

    @Test
    @DisplayName("El calendario se emite como Mono y es el mismo en cada llamada (se carga una vez al arrancar)")
    void emiteElMismoCalendario() {
        var adapter = new CalendarioFestivosCsvAdapter();

        StepVerifier.create(adapter.obtener().zipWith(adapter.obtener()))
                .assertNext(par -> assertThat(par.getT1()).isSameAs(par.getT2()))
                .verifyComplete();
    }

    @Test
    @DisplayName("Un CSV ausente o con una fecha ilegible impide arrancar")
    void csvInvalido() {
        assertThatThrownBy(() -> new CalendarioFestivosCsvAdapter("/festivos-invalido.csv"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new CalendarioFestivosCsvAdapter("/no-existe.csv"))
                .isInstanceOf(IllegalStateException.class);
    }
}
