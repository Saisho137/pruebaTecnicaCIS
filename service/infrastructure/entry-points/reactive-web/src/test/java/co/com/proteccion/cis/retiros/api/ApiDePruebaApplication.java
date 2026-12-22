package co.com.proteccion.cis.retiros.api;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

/** Configuración mínima para los @WebFluxTest de este módulo (el main real vive en app-service). */
@SpringBootApplication
public class ApiDePruebaApplication {

    @Bean
    Clock clock() {
        return Clock.fixed(Instant.parse("2025-02-08T15:00:00Z"), ZoneOffset.UTC);
    }
}
