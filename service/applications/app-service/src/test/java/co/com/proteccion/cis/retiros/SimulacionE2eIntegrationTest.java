package co.com.proteccion.cis.retiros;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.test.StepVerifier;

/** Flujo completo con la base real: controlador → caso de uso → R2DBC → Flyway (spec §9). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SimulacionE2eIntegrationTest extends PostgresDePrueba {

    private static final String BASE = "/api/v1/retiros-parciales/simulaciones";

    /** Gherkin "Educación topada por la matrícula y valorada el siguiente día hábil (RN-07, RN-09)". */
    private static final String EDUCACION = """
            {"fechaRadicacion":"2025-11-26","motivo":"ED","fechaAfiliacion":"2018-02-15",
             "saldoDisponible":80326654.62,"valorEmbargos":23497585.40,"valorMatricula":9490000,
             "montoSolicitado":39522000}
            """;

    @Autowired
    private WebTestClient http;

    @Autowired
    private DatabaseClient db;

    private WebTestClient.ResponseSpec post(String cuerpo, String clave) {
        var peticion = http.post().uri(BASE).contentType(MediaType.APPLICATION_JSON);
        if (clave != null) {
            peticion.header("Idempotency-Key", clave);
        }
        return peticion.bodyValue(cuerpo).exchange();
    }

    private long filas() {
        var conteo = new long[1];
        StepVerifier.create(db.sql("SELECT count(*) AS n FROM simulacion")
                        .map(fila -> fila.get("n", Long.class))
                        .one())
                .consumeNextWith(n -> conteo[0] = n)
                .verifyComplete();
        return conteo[0];
    }

    @Test
    @DisplayName("RN-07/RN-09/RN-11: POST crea la simulación y GET por Location devuelve la misma entrada y resultado")
    void creaYConsulta() {
        var creada = post(EDUCACION, null)
                .expectStatus()
                .isCreated()
                .expectBody(Map.class)
                .returnResult();
        var location = creada.getResponseHeaders().getLocation();
        var cuerpo = creada.getResponseBody();

        assertThat(cuerpo).containsEntry("codigo", "A01");
        @SuppressWarnings("unchecked")
        var datos = (Map<String, Object>) cuerpo.get("datos");
        assertThat(datos).containsEntry("montoAprobado", 9490000).containsEntry("fechaValoracion", "2025-11-27");

        http.get()
                .uri(location.toString())
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(Map.class)
                .isEqualTo(cuerpo);
    }

    @Test
    @DisplayName("RN-12: el mismo POST con la misma Idempotency-Key devuelve la misma simulación y guarda una sola")
    void idempotente() {
        var clave = "7b1e4c52-0f3a-4d4e-9a49-2f1d6c8e5a10";
        var antes = filas();
        var primera = post(EDUCACION, clave).expectStatus().isCreated().returnResult(Map.class);
        var segunda = post(EDUCACION.replace("23497585.40", "23497585.4"), clave);

        segunda.expectStatus()
                .isCreated()
                .expectHeader()
                .valueEquals("Idempotent-Replayed", "true")
                .expectHeader()
                .location(primera.getResponseHeaders().getLocation().toString());
        assertThat(filas()).isEqualTo(antes + 1);

        post(EDUCACION.replace("39522000", "39522001"), clave)
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY)
                .expectBody()
                .jsonPath("$.codigo")
                .isEqualTo("CLAVE_IDEMPOTENCIA_REUTILIZADA");
    }

    @Test
    @DisplayName("RN-11: un 400 de validación y un 422 de calendario no guardan nada")
    void erroresNoGuardan() {
        var antes = filas();

        post(EDUCACION.replace("\"fechaRadicacion\":\"2025-11-26\",", ""), null)
                .expectStatus()
                .isBadRequest()
                .expectBody()
                .jsonPath("$.errores[0].campo")
                .isEqualTo("fechaRadicacion");
        post(EDUCACION.replace("2025-11-26", "2027-12-31"), null)
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY)
                .expectBody()
                .jsonPath("$.codigo")
                .isEqualTo("CALENDARIO_NO_DISPONIBLE");

        assertThat(filas()).isEqualTo(antes);
    }

    @Test
    @DisplayName("RN-01: GET de un id inexistente → 404 R99")
    void inexistente() {
        http.get()
                .uri(BASE + "/00000000-0000-4000-8000-000000000000")
                .exchange()
                .expectStatus()
                .isNotFound()
                .expectBody()
                .jsonPath("$.codigo")
                .isEqualTo("R99");
    }

    @Test
    @DisplayName("Operación: health y sondas responden; Actuator no expone nada más")
    void actuator() {
        http.get().uri("/actuator/health/liveness").exchange().expectStatus().isOk();
        http.get().uri("/actuator/health/readiness").exchange().expectStatus().isOk();
        http.get().uri("/actuator/env").exchange().expectStatus().isNotFound();
    }

    @Test
    @DisplayName("ADR-0002: fuera de prod, Swagger UI responde y OpenAPI describe los dos endpoints")
    void openApi() {
        http.get()
                .uri("/v3/api-docs")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.paths['" + BASE + "'].post")
                .exists()
                .jsonPath("$.paths['" + BASE + "/{id}'].get")
                .exists();
        http.get()
                .uri("/webjars/swagger-ui/index.html")
                .exchange()
                .expectStatus()
                .isOk();
    }
}
