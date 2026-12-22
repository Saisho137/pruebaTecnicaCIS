package co.com.proteccion.cis.retiros.usecase.simularretiro;

import static org.assertj.core.api.Assertions.assertThat;

import co.com.proteccion.cis.retiros.model.simulacion.CalendarioNoDisponibleException;
import co.com.proteccion.cis.retiros.model.simulacion.ClaveIdempotenciaDuplicadaException;
import co.com.proteccion.cis.retiros.model.simulacion.ClaveIdempotenciaReutilizadaException;
import co.com.proteccion.cis.retiros.model.simulacion.CodigoResultado;
import co.com.proteccion.cis.retiros.model.simulacion.PoliticaRetiro;
import co.com.proteccion.cis.retiros.model.simulacion.ResultadoSimulacion;
import co.com.proteccion.cis.retiros.model.simulacion.Simulacion;
import co.com.proteccion.cis.retiros.model.simulacion.SolicitudRetiro;
import co.com.proteccion.cis.retiros.model.simulacion.gateways.SimulacionCommandGateway;
import co.com.proteccion.cis.retiros.usecase.fakes.CalendarioEnMemoria;
import co.com.proteccion.cis.retiros.usecase.fakes.SimulacionesEnMemoria;
import co.com.proteccion.cis.retiros.usecase.fakes.Solicitudes;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class SimularRetiroUseCaseTest {

    private static final Instant AHORA = Instant.parse("2025-02-08T15:00:00Z");
    private static final UUID ID = UUID.fromString("5f0c2b1e-3d4a-4b5c-8d6e-7f8091a2b3c4");
    private static final UUID CLAVE = UUID.fromString("7b1e4c52-0f3a-4d4e-9a49-2f1d6c8e5a10");

    private final SimulacionesEnMemoria simulaciones = new SimulacionesEnMemoria();
    private final CalendarioEnMemoria calendario = new CalendarioEnMemoria();
    private final SimularRetiroUseCase useCase = new SimularRetiroUseCase(
            new PoliticaRetiro(), calendario, simulaciones, Clock.fixed(AHORA, ZoneOffset.UTC), () -> ID);

    @Nested
    class SinClave {

        @Test
        @DisplayName("RN-11: guarda una vez la simulación aprobada con id, resultado y fecha de creación del reloj")
        void guardaLaSimulacion() {
            StepVerifier.create(useCase.simular(Solicitudes.viviendaAprobable()))
                    .assertNext(registrada -> {
                        assertThat(registrada.repetida()).isFalse();
                        var simulacion = registrada.simulacion();
                        assertThat(simulacion.id()).isEqualTo(ID);
                        assertThat(simulacion.fechaCreacion()).isEqualTo(AHORA);
                        assertThat(simulacion.resultado().codigo()).isEqualTo(CodigoResultado.A00);
                        assertThat(simulacion.claveIdempotencia()).isNull();
                    })
                    .verifyComplete();

            assertThat(simulaciones.guardadas()).extracting(Simulacion::id).containsExactly(ID);
        }

        @Test
        @DisplayName("RN-11: un rechazo (R04) también se guarda")
        void guardaElRechazo() {
            StepVerifier.create(useCase.simular(Solicitudes.vivienda("2025-02-08", "0")))
                    .assertNext(
                            r -> assertThat(r.simulacion().resultado().codigo()).isEqualTo(CodigoResultado.R04))
                    .verifyComplete();

            assertThat(simulaciones.guardadas()).hasSize(1);
        }

        @Test
        @DisplayName("RN-09/RN-11: sin calendario para valorar → error 422 y no guarda nada")
        void calendarioNoDisponibleNoGuarda() {
            StepVerifier.create(useCase.simular(Solicitudes.vivienda("2027-12-31", "1300000")))
                    .expectError(CalendarioNoDisponibleException.class)
                    .verify();

            assertThat(simulaciones.escrituras()).isZero();
        }
    }

    @Nested
    class ConClave {

        @Test
        @DisplayName("RN-12: la primera solicitud con clave se guarda con esa clave")
        void primeraVez() {
            StepVerifier.create(useCase.simular(Solicitudes.viviendaAprobable(), CLAVE))
                    .assertNext(r -> {
                        assertThat(r.repetida()).isFalse();
                        assertThat(r.simulacion().claveIdempotencia()).isEqualTo(CLAVE);
                    })
                    .verifyComplete();
        }

        @Test
        @DisplayName(
                "RN-12: misma clave y misma solicitud → la simulación guardada, sin guardar ni consultar el calendario")
        void repeticion() {
            var guardada = guardadaConClave(Solicitudes.viviendaAprobable());

            StepVerifier.create(useCase.simular(Solicitudes.viviendaAprobable(), CLAVE))
                    .assertNext(r -> {
                        assertThat(r.repetida()).isTrue();
                        assertThat(r.simulacion()).isEqualTo(guardada);
                    })
                    .verifyComplete();

            assertThat(simulaciones.escrituras()).isZero();
            assertThat(calendario.consultas()).isZero();
        }

        @Test
        @DisplayName("RN-12: misma clave con 1300000.00 en vez de 1300000 → repetición, no 422")
        void repeticionConMontoNormalizado() {
            guardadaConClave(Solicitudes.viviendaAprobable());

            StepVerifier.create(useCase.simular(Solicitudes.vivienda("2025-02-08", "1300000.00"), CLAVE))
                    .assertNext(r -> assertThat(r.repetida()).isTrue())
                    .verifyComplete();
        }

        @Test
        @DisplayName("RN-12: misma clave con otra solicitud → ClaveIdempotenciaReutilizadaException (422)")
        void claveReutilizada() {
            guardadaConClave(Solicitudes.viviendaAprobable());

            StepVerifier.create(useCase.simular(Solicitudes.vivienda("2025-02-08", "1300001"), CLAVE))
                    .expectError(ClaveIdempotenciaReutilizadaException.class)
                    .verify();

            assertThat(simulaciones.escrituras()).isZero();
        }

        @Test
        @DisplayName("RN-12: si otra solicitud con la misma clave gana la carrera, devuelve la ganadora")
        void carrera() {
            var ganadora = simulacionConClave(Solicitudes.viviendaAprobable());
            simulaciones.competirCon(ganadora);

            StepVerifier.create(useCase.simular(Solicitudes.viviendaAprobable(), CLAVE))
                    .assertNext(r -> {
                        assertThat(r.repetida()).isTrue();
                        assertThat(r.simulacion().id()).isEqualTo(ganadora.id());
                    })
                    .verifyComplete();

            assertThat(simulaciones.guardadas()).containsExactly(ganadora);
        }

        @Test
        @DisplayName("RN-12: carrera con otra solicitud distinta bajo la misma clave → 422")
        void carreraConOtraSolicitud() {
            simulaciones.competirCon(simulacionConClave(Solicitudes.vivienda("2025-02-08", "999")));

            StepVerifier.create(useCase.simular(Solicitudes.viviendaAprobable(), CLAVE))
                    .expectError(ClaveIdempotenciaReutilizadaException.class)
                    .verify();
        }

        @Test
        @DisplayName("RN-12/RN-11: un reintento tras un 422 de calendario se procesa como nuevo")
        void reintentoTrasCalendario() {
            var sinCobertura = Solicitudes.vivienda("2027-12-31", "1300000");
            StepVerifier.create(useCase.simular(sinCobertura, CLAVE))
                    .expectError(CalendarioNoDisponibleException.class)
                    .verify();

            StepVerifier.create(useCase.simular(Solicitudes.viviendaAprobable(), CLAVE))
                    .assertNext(r -> assertThat(r.repetida()).isFalse())
                    .verifyComplete();
        }

        private Simulacion guardadaConClave(SolicitudRetiro solicitud) {
            var guardada = simulacionConClave(solicitud);
            simulaciones.precargar(guardada);
            return guardada;
        }

        private Simulacion simulacionConClave(SolicitudRetiro solicitud) {
            return new Simulacion(
                    UUID.fromString("11111111-2222-4333-8444-555555555555"),
                    solicitud,
                    new ResultadoSimulacion(
                            CodigoResultado.A00, new BigDecimal("1300000"), LocalDate.parse("2025-02-08")),
                    Instant.parse("2025-02-08T14:00:00Z"),
                    CLAVE);
        }
    }

    @Test
    @DisplayName("RN-11: la fecha de creación se trunca a microsegundos, la precisión de TIMESTAMPTZ")
    void fechaDeCreacionEnMicrosegundos() {
        var conNanos = new SimularRetiroUseCase(
                new PoliticaRetiro(),
                calendario,
                simulaciones,
                Clock.fixed(Instant.parse("2025-02-08T15:00:00.123456789Z"), ZoneOffset.UTC),
                () -> ID);

        StepVerifier.create(conNanos.simular(Solicitudes.viviendaAprobable()))
                .assertNext(registrada -> assertThat(registrada.simulacion().fechaCreacion())
                        .isEqualTo(Instant.parse("2025-02-08T15:00:00.123456Z")))
                .verifyComplete();
    }

    @Test
    @DisplayName("RN-09: un calendario que no emite es CALENDARIO_NO_DISPONIBLE, no una respuesta vacía")
    void calendarioVacio() {
        var sinCalendario = new SimularRetiroUseCase(
                new PoliticaRetiro(), Mono::empty, simulaciones, Clock.fixed(AHORA, ZoneOffset.UTC), () -> ID);

        StepVerifier.create(sinCalendario.simular(Solicitudes.viviendaAprobable()))
                .expectError(CalendarioNoDisponibleException.class)
                .verify();
        assertThat(simulaciones.guardadas()).isEmpty();
    }

    @Test
    @DisplayName("Un error de escritura distinto de la clave duplicada se propaga sin reintentos")
    void propagaErroresDelGateway() {
        var fallo = new IllegalStateException("base caída");
        var useCaseConFallo = new SimularRetiroUseCase(
                new PoliticaRetiro(),
                calendario,
                new SimulacionesQueFallan(fallo),
                Clock.fixed(AHORA, ZoneOffset.UTC),
                () -> ID);

        StepVerifier.create(useCaseConFallo.simular(Solicitudes.viviendaAprobable(), CLAVE))
                .expectErrorMatches(e -> e == fallo)
                .verify();
    }

    @Test
    @DisplayName("RN-12: si la ganadora de la carrera no se puede releer, el error de clave duplicada se propaga")
    void carreraSinGanadoraLegible() {
        var useCaseSinRelectura = new SimularRetiroUseCase(
                new PoliticaRetiro(),
                calendario,
                new SimulacionesQueFallan(new ClaveIdempotenciaDuplicadaException()),
                Clock.fixed(AHORA, ZoneOffset.UTC),
                () -> ID);

        StepVerifier.create(useCaseSinRelectura.simular(Solicitudes.viviendaAprobable(), CLAVE))
                .expectError(ClaveIdempotenciaDuplicadaException.class)
                .verify();
    }

    private record SimulacionesQueFallan(RuntimeException error) implements SimulacionCommandGateway {

        @Override
        public Mono<Void> guardar(Simulacion simulacion) {
            return Mono.error(error);
        }

        @Override
        public Mono<Simulacion> buscarPorClaveIdempotencia(UUID clave) {
            return Mono.empty();
        }
    }
}
