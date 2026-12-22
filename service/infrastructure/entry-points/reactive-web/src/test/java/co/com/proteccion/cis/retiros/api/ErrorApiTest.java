package co.com.proteccion.cis.retiros.api;

import static org.assertj.core.api.Assertions.assertThat;

import co.com.proteccion.cis.retiros.api.http.LimiteSolicitudesExcedidoException;
import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpStatusCode;

class ErrorApiTest {

    @ParameterizedTest(name = "§3.3: estado {0} → {1}")
    @CsvSource({
        "400, SOLICITUD_INVALIDA",
        "404, RECURSO_NO_ENCONTRADO",
        "405, METODO_NO_PERMITIDO",
        "413, SOLICITUD_DEMASIADO_GRANDE",
        "415, TIPO_NO_SOPORTADO",
        "409, SOLICITUD_INVALIDA",
        "503, ERROR_INTERNO"
    })
    @DisplayName("§3.3: un estado decidido por el framework se traduce a un código del envelope")
    void porEstado(int estado, String codigo) {
        assertThat(ErrorApi.porEstado(HttpStatusCode.valueOf(estado)).codigo()).isEqualTo(codigo);
    }

    @ParameterizedTest(name = "Retry-After de {0} ms → {1} s")
    @CsvSource({"40000, 40", "40001, 41", "0, 1"})
    @DisplayName("ADR-0005: Retry-After redondea hacia arriba y nunca es 0")
    void retryAfter(long milisegundos, String segundos) {
        var respuesta =
                RespuestasError.limiteExcedido(new LimiteSolicitudesExcedidoException(Duration.ofMillis(milisegundos)));

        assertThat(respuesta.getHeaders().getFirst("Retry-After")).isEqualTo(segundos);
    }
}
