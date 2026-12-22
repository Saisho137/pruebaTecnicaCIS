package co.com.proteccion.cis.retiros.r2dbc.simulacion;

import static org.assertj.core.api.Assertions.assertThat;

import co.com.proteccion.cis.retiros.model.simulacion.ClaveIdempotenciaDuplicadaException;
import co.com.proteccion.cis.retiros.model.simulacion.CodigoResultado;
import co.com.proteccion.cis.retiros.model.simulacion.ResultadoSimulacion;
import co.com.proteccion.cis.retiros.model.simulacion.Simulacion;
import co.com.proteccion.cis.retiros.model.simulacion.SolicitudRetiro;
import io.r2dbc.postgresql.PostgresqlConnectionConfiguration;
import io.r2dbc.postgresql.PostgresqlConnectionFactory;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.r2dbc.core.DatabaseClient;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import reactor.test.StepVerifier;

/** Adaptadores contra PostgreSQL 16 real con las migraciones Flyway de app-service (ADR-0003). */
@Testcontainers
class SimulacionR2dbcAdapterIntegrationTest {

    @Container
    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    private static DatabaseClient db;

    private SimulacionCommandAdapter comando;
    private SimulacionQueryAdapter consulta;

    @BeforeAll
    static void migrar() {
        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("filesystem:" + System.getProperty("migraciones.dir"))
                .load()
                .migrate();
        db = DatabaseClient.create(new PostgresqlConnectionFactory(PostgresqlConnectionConfiguration.builder()
                .host(POSTGRES.getHost())
                .port(POSTGRES.getFirstMappedPort())
                .database(POSTGRES.getDatabaseName())
                .username(POSTGRES.getUsername())
                .password(POSTGRES.getPassword())
                .build()));
    }

    @BeforeEach
    void limpiar() {
        comando = new SimulacionCommandAdapter(db);
        consulta = new SimulacionQueryAdapter(db);
        StepVerifier.create(db.sql("DELETE FROM simulacion").then()).verifyComplete();
    }

    @Test
    @DisplayName("RN-11: guarda y relee una aprobada con cada campo y la escala del DDS")
    void aprobada() {
        var simulacion = simulacion(
                UUID.fromString("5f0c2b1e-3d4a-4b5c-8d6e-7f8091a2b3c4"),
                new ResultadoSimulacion(CodigoResultado.A00, new BigDecimal("1300000"), LocalDate.parse("2025-02-08")),
                null);

        StepVerifier.create(comando.guardar(simulacion).then(consulta.buscarPorId(simulacion.id())))
                .assertNext(leida -> {
                    assertThat(leida).isEqualTo(simulacion);
                    assertThat(leida.solicitud().saldoDisponible()).isEqualTo(new BigDecimal("22212395.12"));
                    assertThat(leida.resultado().montoAprobado()).isEqualTo(new BigDecimal("1300000"));
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("RN-10/RN-11: guarda y relee un rechazo con fecha de valoración nula")
    void rechazo() {
        var simulacion = simulacion(
                UUID.fromString("6a1d3c2f-4e5b-4c6d-9e7f-8091a2b3c4d5"),
                ResultadoSimulacion.rechazo(CodigoResultado.R03),
                null);

        StepVerifier.create(comando.guardar(simulacion).then(consulta.buscarPorId(simulacion.id())))
                .assertNext(leida -> {
                    assertThat(leida.resultado().fechaValoracion()).isNull();
                    assertThat(leida.resultado().codigo()).isEqualTo(CodigoResultado.R03);
                    assertThat(leida.resultado().montoAprobado()).isEqualByComparingTo(BigDecimal.ZERO);
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("RN-01: un id inexistente se lee como vacío")
    void inexistente() {
        StepVerifier.create(consulta.buscarPorId(UUID.fromString("00000000-0000-4000-8000-000000000000")))
                .verifyComplete();
    }

    @Test
    @DisplayName("RN-12: busca por clave de idempotencia; sin clave no encuentra nada")
    void porClave() {
        var clave = UUID.fromString("7b1e4c52-0f3a-4d4e-9a49-2f1d6c8e5a10");
        var simulacion = simulacion(
                UUID.fromString("7c2e4d3a-5f6b-4d7e-8f90-a1b2c3d4e5f6"),
                ResultadoSimulacion.rechazo(CodigoResultado.R04),
                clave);

        StepVerifier.create(comando.guardar(simulacion).then(comando.buscarPorClaveIdempotencia(clave)))
                .expectNext(simulacion)
                .verifyComplete();
        StepVerifier.create(comando.buscarPorClaveIdempotencia(UUID.fromString("00000000-0000-4000-8000-000000000001")))
                .verifyComplete();
    }

    @Test
    @DisplayName("RN-12: una segunda simulación con la misma clave → ClaveIdempotenciaDuplicadaException")
    void claveDuplicada() {
        var clave = UUID.fromString("7b1e4c52-0f3a-4d4e-9a49-2f1d6c8e5a10");
        var primera = simulacion(
                UUID.fromString("8d3f5e4b-6a7c-4e8f-9a01-b2c3d4e5f6a7"),
                ResultadoSimulacion.rechazo(CodigoResultado.R04),
                clave);
        var segunda = simulacion(
                UUID.fromString("9e4a6f5c-7b8d-4f9a-8b12-c3d4e5f6a7b8"),
                ResultadoSimulacion.rechazo(CodigoResultado.R04),
                clave);

        StepVerifier.create(comando.guardar(primera).then(comando.guardar(segunda)))
                .expectError(ClaveIdempotenciaDuplicadaException.class)
                .verify();
    }

    @Test
    @DisplayName("RN-11: varias simulaciones sin clave no chocan entre sí")
    void variasSinClave() {
        var una = simulacion(
                UUID.fromString("a1b2c3d4-e5f6-4a7b-8c9d-0e1f2a3b4c5d"),
                ResultadoSimulacion.rechazo(CodigoResultado.R01),
                null);
        var otra = simulacion(
                UUID.fromString("b2c3d4e5-f6a7-4b8c-9d0e-1f2a3b4c5d6e"),
                ResultadoSimulacion.rechazo(CodigoResultado.R01),
                null);

        StepVerifier.create(comando.guardar(una).then(comando.guardar(otra))).verifyComplete();
    }

    private static Simulacion simulacion(UUID id, ResultadoSimulacion resultado, UUID clave) {
        var solicitud = new SolicitudRetiro(
                LocalDate.parse("2025-02-08"),
                "VI",
                LocalDate.parse("2006-11-12"),
                new BigDecimal("22212395.12"),
                new BigDecimal("8591500.05"),
                new BigDecimal("0"),
                new BigDecimal("1300000"));
        return new Simulacion(id, solicitud, resultado, Instant.parse("2025-02-08T15:00:00Z"), clave);
    }
}
