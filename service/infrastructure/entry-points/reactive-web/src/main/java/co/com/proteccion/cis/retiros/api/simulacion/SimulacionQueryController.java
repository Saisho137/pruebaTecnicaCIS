package co.com.proteccion.cis.retiros.api.simulacion;

import co.com.proteccion.cis.retiros.api.RespuestaApi;
import co.com.proteccion.cis.retiros.usecase.consultarsimulacion.ConsultarSimulacionUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/** Lado consulta (CQRS): lee una simulación guardada, nunca escribe. */
@RestController
@RequestMapping(SimulacionApi.BASE)
@Tag(name = "Simulaciones de retiro parcial")
public class SimulacionQueryController {

    private final ConsultarSimulacionUseCase consultarSimulacion;

    public SimulacionQueryController(ConsultarSimulacionUseCase consultarSimulacion) {
        this.consultarSimulacion = consultarSimulacion;
    }

    @GetMapping(path = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Consulta una simulación guardada con su entrada y su resultado")
    @ApiResponse(responseCode = "200", description = "Simulación encontrada")
    @ApiResponse(responseCode = "400", description = "SOLICITUD_INVALIDA: el id no es un UUID")
    @ApiResponse(responseCode = "404", description = "R99: la simulación no existe")
    public Mono<RespuestaApi<SimulacionResponse>> consultar(@PathVariable UUID id) {
        return consultarSimulacion.consultar(id).map(SimulacionResponse::envelope);
    }
}
