package co.com.proteccion.cis.retiros.api.simulacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import co.com.proteccion.cis.retiros.model.simulacion.CalendarioNoDisponibleException;
import co.com.proteccion.cis.retiros.model.simulacion.ClaveIdempotenciaReutilizadaException;
import co.com.proteccion.cis.retiros.model.simulacion.CodigoResultado;
import co.com.proteccion.cis.retiros.usecase.simularretiro.SimulacionRegistrada;
import co.com.proteccion.cis.retiros.usecase.simularretiro.SimularRetiroUseCase;
import java.math.BigDecimal;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

@WebFluxTest(SimulacionCommandController.class)
class SimulacionCommandControllerTest {

    @Autowired
    private WebTestClient http;

    @MockitoBean
    private SimularRetiroUseCase simularRetiro;

    private WebTestClient.ResponseSpec post(String cuerpo) {
        return http.post()
                .uri(SimulacionApi.BASE)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(cuerpo)
                .exchange();
    }

    @Nested
    class Creada {

        @Test
        @DisplayName("RN-11: 201 con Location y el envelope con el resultado y la entrada")
        void aprobada() {
            when(simularRetiro.simular(Fixtures.solicitud()))
                    .thenReturn(Mono.just(new SimulacionRegistrada(Fixtures.aprobada(), false)));

            post(Fixtures.CUERPO_VALIDO)
                    .expectStatus()
                    .isCreated()
                    .expectHeader()
                    .location(SimulacionApi.BASE + "/" + Fixtures.ID)
                    .expectHeader()
                    .doesNotExist(SimulacionApi.IDEMPOTENT_REPLAYED)
                    .expectBody()
                    .jsonPath("$.codigo")
                    .isEqualTo("A00")
                    .jsonPath("$.descripcion")
                    .isEqualTo("Aprobado por el valor solicitado")
                    .jsonPath("$.errores")
                    .isEmpty()
                    .jsonPath("$.datos.id")
                    .isEqualTo(Fixtures.ID.toString())
                    .jsonPath("$.datos.motivo")
                    .isEqualTo("VI")
                    .jsonPath("$.datos.saldoDisponible")
                    .isEqualTo(22212395.12)
                    .jsonPath("$.datos.montoAprobado")
                    .isEqualTo(1300000)
                    .jsonPath("$.datos.fechaValoracion")
                    .isEqualTo("2025-02-08")
                    .jsonPath("$.datos.fechaCreacion")
                    .isEqualTo("2025-02-08T15:00:00Z");
        }

        @Test
        @DisplayName("RN-10: un rechazo es 201 con monto 0 y fechaValoracion null incluida")
        void rechazo() {
            when(simularRetiro.simular(any()))
                    .thenReturn(Mono.just(new SimulacionRegistrada(Fixtures.rechazada(CodigoResultado.R03), false)));

            post(Fixtures.CUERPO_VALIDO)
                    .expectStatus()
                    .isCreated()
                    .expectBody()
                    .jsonPath("$.codigo")
                    .isEqualTo("R03")
                    .jsonPath("$.descripcion")
                    .isEqualTo("Sin saldo disponible")
                    .jsonPath("$.datos.montoAprobado")
                    .isEqualTo(0)
                    .jsonPath("$.datos")
                    .value(datos -> assertThat(((Map<?, ?>) datos).containsKey("fechaValoracion"))
                            .isTrue())
                    .jsonPath("$.datos.fechaValoracion")
                    .isEmpty();
        }

        @Test
        @DisplayName("RN-12: con Idempotency-Key usa la clave; una repetición lleva Idempotent-Replayed: true")
        void repeticionIdempotente() {
            when(simularRetiro.simular(Fixtures.solicitud(), Fixtures.CLAVE))
                    .thenReturn(Mono.just(new SimulacionRegistrada(Fixtures.aprobada(), true)));

            http.post()
                    .uri(SimulacionApi.BASE)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header(SimulacionApi.IDEMPOTENCY_KEY, Fixtures.CLAVE.toString())
                    .bodyValue(Fixtures.CUERPO_VALIDO)
                    .exchange()
                    .expectStatus()
                    .isCreated()
                    .expectHeader()
                    .valueEquals(SimulacionApi.IDEMPOTENT_REPLAYED, "true")
                    .expectHeader()
                    .location(SimulacionApi.BASE + "/" + Fixtures.ID);
        }

        @Test
        @DisplayName("§3.1: un monto 15P 2 con menos decimales se lleva a escala 2 antes del caso de uso")
        void normalizaEscala() {
            when(simularRetiro.simular(any()))
                    .thenReturn(Mono.just(new SimulacionRegistrada(Fixtures.aprobada(), false)));

            post(Fixtures.CUERPO_VALIDO.replace("8591500.05", "8591500.1"))
                    .expectStatus()
                    .isCreated();

            verify(simularRetiro)
                    .simular(argThat(solicitud -> solicitud.valorEmbargos().equals(new BigDecimal("8591500.10"))));
        }
    }

    @Nested
    class Invalida {

        @ParameterizedTest(name = "§3.1: {0} → 400 en el campo {1}")
        @CsvSource(
                delimiter = '|',
                value = {
                    "\"fechaRadicacion\":\"2025-02-08\"|fechaRadicacion",
                    "\"motivo\":\"VI\"|motivo",
                    "\"saldoDisponible\":22212395.12|saldoDisponible",
                    "\"montoSolicitado\":1300000|montoSolicitado",
                    "\"fechaAfiliacion\":\"2006-11-12\"|fechaAfiliacion",
                    "\"valorEmbargos\":8591500.05|valorEmbargos",
                    "\"valorMatricula\":0|valorMatricula"
                })
        @DisplayName("§3.1: campo obligatorio ausente → 400 con el campo en errores")
        void campoAusente(String fragmento, String campo) {
            var cuerpo = Fixtures.CUERPO_VALIDO.replace(fragmento, "\"x\":1");

            post(cuerpo)
                    .expectStatus()
                    .isBadRequest()
                    .expectBody()
                    .jsonPath("$.codigo")
                    .isEqualTo("SOLICITUD_INVALIDA")
                    .jsonPath("$.datos")
                    .isEmpty()
                    .jsonPath("$.errores[0].campo")
                    .isEqualTo(campo)
                    .jsonPath("$.errores[0].mensaje")
                    .isEqualTo("es obligatorio");
            verifyNoInteractions(simularRetiro);
        }

        @ParameterizedTest(name = "§3.1: {0} fuera del rango L (ISO) → 400 en {1}")
        @CsvSource({
            "\"fechaRadicacion\":\"+10000-01-01\", fechaRadicacion",
            "\"fechaAfiliacion\":\"+999999999-12-31\", fechaAfiliacion",
            "\"fechaAfiliacion\":\"0000-12-31\", fechaAfiliacion"
        })
        @DisplayName("§3.1: una fecha fuera de 0001-01-01…9999-12-31 es 400, no 500 al guardarla")
        void fechaFueraDeRango(String fecha, String campo) {
            var nombre = fecha.substring(0, fecha.indexOf(':') + 1);
            var cuerpo = Fixtures.CUERPO_VALIDO.replaceFirst(
                    Pattern.quote(nombre) + "\"[^\"]*\"", Matcher.quoteReplacement(fecha));

            post(cuerpo)
                    .expectStatus()
                    .isBadRequest()
                    .expectBody()
                    .jsonPath("$.codigo")
                    .isEqualTo("SOLICITUD_INVALIDA")
                    .jsonPath("$.errores[0].campo")
                    .isEqualTo(campo)
                    .jsonPath("$.errores[0].mensaje")
                    .isEqualTo("debe estar entre 0001-01-01 y 9999-12-31");
            verifyNoInteractions(simularRetiro);
        }

        @ParameterizedTest(name = "§3.1: {0} → {1}")
        @CsvSource(
                delimiter = '|',
                value = {
                    "\"motivo\":\"vi\"|motivo",
                    "\"motivo\":\"VIV\"|motivo",
                    "\"montoSolicitado\":1300000.5|montoSolicitado",
                    "\"valorMatricula\":12345678901234|valorMatricula",
                    "\"saldoDisponible\":-0.01|saldoDisponible",
                    "\"valorEmbargos\":1.123|valorEmbargos",
                    "\"saldoDisponible\":12345678901234.00|saldoDisponible",
                    "\"montoSolicitado\":1300000.00|montoSolicitado",
                    "\"valorEmbargos\":-0.01|valorEmbargos",
                    "\"valorMatricula\":-1|valorMatricula",
                    "\"montoSolicitado\":12345678901234|montoSolicitado",
                    "\"valorEmbargos\":12345678901234.00|valorEmbargos"
                })
        @DisplayName("§3.1: patrón, decimales, precisión del DDS o negativos → 400 sin el valor rechazado")
        void valorInvalido(String reemplazo, String campo) {
            var nombre = reemplazo.substring(0, reemplazo.indexOf(':'));
            var cuerpo = Fixtures.CUERPO_VALIDO.replaceFirst(nombre + ":[^,}]+", reemplazo);

            post(cuerpo)
                    .expectStatus()
                    .isBadRequest()
                    .expectBody()
                    .jsonPath("$.errores[0].campo")
                    .isEqualTo(campo)
                    .jsonPath("$.errores[1]")
                    .doesNotExist()
                    .consumeWith(r -> assertThat(new String(r.getResponseBody()))
                            .doesNotContain(reemplazo.substring(reemplazo.indexOf(':') + 1)));
            verifyNoInteractions(simularRetiro);
        }

        @Test
        @DisplayName("RN-02/P-09: un monto ≤ 0 no es error de validación, llega al caso de uso")
        void montoNegativoNoEsError() {
            when(simularRetiro.simular(any()))
                    .thenReturn(Mono.just(new SimulacionRegistrada(Fixtures.rechazada(CodigoResultado.R04), false)));

            post(Fixtures.CUERPO_VALIDO.replace("1300000}", "-50000}"))
                    .expectStatus()
                    .isCreated()
                    .expectBody()
                    .jsonPath("$.codigo")
                    .isEqualTo("R04");
        }

        @ParameterizedTest(name = "§3.3: cuerpo {0} → 400")
        @CsvSource(
                delimiter = '|',
                value = {"{\"fechaRadicacion\":", "{\"fechaRadicacion\":\"2025-13-40\"}", "[]"})
        @DisplayName("§3.3: JSON ilegible o fecha mal formada → 400 SOLICITUD_INVALIDA sin detalles internos")
        void ilegible(String cuerpo) {
            post(cuerpo)
                    .expectStatus()
                    .isBadRequest()
                    .expectBody()
                    .jsonPath("$.codigo")
                    .isEqualTo("SOLICITUD_INVALIDA")
                    .jsonPath("$.descripcion")
                    .isEqualTo("La solicitud no se puede leer")
                    .consumeWith(r ->
                            assertThat(new String(r.getResponseBody())).doesNotContain("Exception", "jackson", "at "));
            verifyNoInteractions(simularRetiro);
        }

        @Test
        @DisplayName("RN-12: Idempotency-Key que no es UUID → 400")
        void claveMalFormada() {
            http.post()
                    .uri(SimulacionApi.BASE)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header(SimulacionApi.IDEMPOTENCY_KEY, "no-es-uuid")
                    .bodyValue(Fixtures.CUERPO_VALIDO)
                    .exchange()
                    .expectStatus()
                    .isBadRequest()
                    .expectBody()
                    .jsonPath("$.codigo")
                    .isEqualTo("SOLICITUD_INVALIDA");
            verifyNoInteractions(simularRetiro);
        }

        @Test
        @DisplayName("§3.3: Content-Type distinto de JSON → 415 TIPO_NO_SOPORTADO")
        void tipoNoSoportado() {
            http.post()
                    .uri(SimulacionApi.BASE)
                    .contentType(MediaType.TEXT_PLAIN)
                    .bodyValue("hola")
                    .exchange()
                    .expectStatus()
                    .isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                    .expectBody()
                    .jsonPath("$.codigo")
                    .isEqualTo("TIPO_NO_SOPORTADO");
        }

        @Test
        @DisplayName("§3.3: cuerpo mayor que 16 KB → 413 SOLICITUD_DEMASIADO_GRANDE")
        void demasiadoGrande() {
            var relleno = "x".repeat(17 * 1024);
            post(Fixtures.CUERPO_VALIDO.replace("{", "{\"relleno\":\"" + relleno + "\","))
                    .expectStatus()
                    .isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE)
                    .expectBody()
                    .jsonPath("$.codigo")
                    .isEqualTo("SOLICITUD_DEMASIADO_GRANDE");
            verifyNoInteractions(simularRetiro);
        }
    }

    @Nested
    class ErroresDelCasoDeUso {

        @Test
        @DisplayName("RN-09: sin calendario → 422 CALENDARIO_NO_DISPONIBLE")
        void calendario() {
            when(simularRetiro.simular(any())).thenReturn(Mono.error(new CalendarioNoDisponibleException()));

            post(Fixtures.CUERPO_VALIDO)
                    .expectStatus()
                    .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY)
                    .expectBody()
                    .jsonPath("$.codigo")
                    .isEqualTo("CALENDARIO_NO_DISPONIBLE")
                    .jsonPath("$.datos")
                    .isEmpty();
        }

        @Test
        @DisplayName("RN-12: clave reutilizada con otra solicitud → 422 CLAVE_IDEMPOTENCIA_REUTILIZADA")
        void claveReutilizada() {
            when(simularRetiro.simular(any(), any()))
                    .thenReturn(Mono.error(new ClaveIdempotenciaReutilizadaException()));

            http.post()
                    .uri(SimulacionApi.BASE)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header(SimulacionApi.IDEMPOTENCY_KEY, Fixtures.CLAVE.toString())
                    .bodyValue(Fixtures.CUERPO_VALIDO)
                    .exchange()
                    .expectStatus()
                    .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY)
                    .expectBody()
                    .jsonPath("$.codigo")
                    .isEqualTo("CLAVE_IDEMPOTENCIA_REUTILIZADA");
        }

        @Test
        @DisplayName("§3.3: error inesperado → 500 ERROR_INTERNO sin traza ni mensaje interno")
        void inesperado() {
            when(simularRetiro.simular(any()))
                    .thenReturn(Mono.error(new IllegalStateException("conexión rota a db:5432")));

            post(Fixtures.CUERPO_VALIDO)
                    .expectStatus()
                    .isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                    .expectBody()
                    .jsonPath("$.codigo")
                    .isEqualTo("ERROR_INTERNO")
                    .jsonPath("$.descripcion")
                    .isEqualTo("Error interno")
                    .consumeWith(
                            r -> assertThat(new String(r.getResponseBody())).doesNotContain("5432", "IllegalState"));
        }
    }
}
