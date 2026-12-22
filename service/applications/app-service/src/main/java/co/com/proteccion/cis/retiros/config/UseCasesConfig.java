package co.com.proteccion.cis.retiros.config;

import co.com.proteccion.cis.retiros.model.simulacion.PoliticaRetiro;
import co.com.proteccion.cis.retiros.model.simulacion.gateways.CalendarioFestivosGateway;
import co.com.proteccion.cis.retiros.model.simulacion.gateways.SimulacionCommandGateway;
import co.com.proteccion.cis.retiros.model.simulacion.gateways.SimulacionQueryGateway;
import co.com.proteccion.cis.retiros.usecase.consultarsimulacion.ConsultarSimulacionUseCase;
import co.com.proteccion.cis.retiros.usecase.simularretiro.SimularRetiroUseCase;
import java.time.Clock;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Registra el dominio, que no conoce Spring: política, casos de uso y reloj (ADR-0002). */
@Configuration
public class UseCasesConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    PoliticaRetiro politicaRetiro() {
        return new PoliticaRetiro();
    }

    @Bean
    SimularRetiroUseCase simularRetiroUseCase(
            PoliticaRetiro politica,
            CalendarioFestivosGateway calendario,
            SimulacionCommandGateway simulaciones,
            Clock clock) {
        return new SimularRetiroUseCase(politica, calendario, simulaciones, clock, UUID::randomUUID);
    }

    @Bean
    ConsultarSimulacionUseCase consultarSimulacionUseCase(SimulacionQueryGateway simulaciones) {
        return new ConsultarSimulacionUseCase(simulaciones);
    }
}
