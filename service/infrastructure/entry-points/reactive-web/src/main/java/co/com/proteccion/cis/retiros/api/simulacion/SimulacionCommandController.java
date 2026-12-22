package co.com.proteccion.cis.retiros.api.simulacion;

import co.com.proteccion.cis.retiros.api.RespuestaApi;
import co.com.proteccion.cis.retiros.usecase.simularretiro.SimulacionRegistrada;
import co.com.proteccion.cis.retiros.usecase.simularretiro.SimularRetiroUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/** Lado comando (CQRS): simula y guarda. Responde 201 con {@code Location} también en los rechazos R01–R04. */
@RestController
@RequestMapping(SimulacionApi.BASE)
@Tag(name = "Simulaciones de retiro parcial")
public class SimulacionCommandController {

    private static final Logger log = LoggerFactory.getLogger(SimulacionCommandController.class);

    private final SimularRetiroUseCase simularRetiro;

    public SimulacionCommandController(SimularRetiroUseCase simularRetiro) {
        this.simularRetiro = simularRetiro;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Simula un retiro parcial de cesantías y guarda la simulación")
    @ApiResponse(responseCode = "201", description = "Simulación creada: aprobada (A00, A01) o rechazada (R01–R04)")
    @ApiResponse(responseCode = "400", description = "SOLICITUD_INVALIDA: campos inválidos o cuerpo ilegible")
    @ApiResponse(responseCode = "413", description = "SOLICITUD_DEMASIADO_GRANDE")
    @ApiResponse(responseCode = "415", description = "TIPO_NO_SOPORTADO")
    @ApiResponse(responseCode = "422", description = "CALENDARIO_NO_DISPONIBLE o CLAVE_IDEMPOTENCIA_REUTILIZADA")
    @ApiResponse(responseCode = "429", description = "LIMITE_SOLICITUDES_EXCEDIDO, con Retry-After")
    public Mono<ResponseEntity<RespuestaApi<SimulacionResponse>>> simular(
            @Valid @RequestBody SimularRetiroRequest request,
            @Parameter(description = "UUID opcional para reintentar sin duplicar la simulación (RN-12)")
                    @RequestHeader(name = SimulacionApi.IDEMPOTENCY_KEY, required = false)
                    UUID claveIdempotencia) {
        var solicitud = request.aDominio();
        var registro = claveIdempotencia == null
                ? simularRetiro.simular(solicitud)
                : simularRetiro.simular(solicitud, claveIdempotencia);
        return registro.doOnNext(SimulacionCommandController::registrarEnLog)
                .map(SimulacionCommandController::respuesta);
    }

    private static ResponseEntity<RespuestaApi<SimulacionResponse>> respuesta(SimulacionRegistrada registrada) {
        var simulacion = registrada.simulacion();
        var creada = ResponseEntity.created(URI.create(SimulacionApi.BASE + "/" + simulacion.id()));
        if (registrada.repetida()) {
            creada.header(SimulacionApi.IDEMPOTENT_REPLAYED, "true");
        }
        return creada.body(SimulacionResponse.envelope(simulacion));
    }

    /** Solo id y código: nunca saldos, embargos ni montos (CLAUDE.md, Seguridad). */
    private static void registrarEnLog(SimulacionRegistrada registrada) {
        var simulacion = registrada.simulacion();
        log.info(
                "Simulación {} con resultado {}{}",
                simulacion.id(),
                simulacion.resultado().codigo(),
                registrada.repetida() ? " (repetición idempotente)" : "");
    }
}
