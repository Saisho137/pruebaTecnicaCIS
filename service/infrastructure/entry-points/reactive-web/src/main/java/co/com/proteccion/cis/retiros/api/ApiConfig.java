package co.com.proteccion.cis.retiros.api;

import co.com.proteccion.cis.retiros.api.http.LimitadorSolicitudes;
import co.com.proteccion.cis.retiros.api.http.LimiteSolicitudesProperties;
import com.fasterxml.jackson.core.JsonGenerator;
import java.time.Clock;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.codec.ServerCodecConfigurer;
import org.springframework.util.unit.DataSize;
import org.springframework.web.reactive.config.WebFluxConfigurer;

/** Configuración del borde HTTP que forma parte del contrato (spec §3.2-3.3, ADR-0005). */
@Configuration
@EnableConfigurationProperties(LimiteSolicitudesProperties.class)
public class ApiConfig implements WebFluxConfigurer {

    /** Cuerpo máximo: más allá responde 413 {@code SOLICITUD_DEMASIADO_GRANDE}. */
    static final DataSize CUERPO_MAXIMO = DataSize.ofKilobytes(16);

    @Override
    public void configureHttpMessageCodecs(ServerCodecConfigurer configurer) {
        configurer.defaultCodecs().maxInMemorySize((int) CUERPO_MAXIMO.toBytes());
    }

    /** Montos como número JSON plano, nunca en notación científica. */
    @Bean
    Jackson2ObjectMapperBuilderCustomizer montosPlanos() {
        return builder -> builder.featuresToEnable(JsonGenerator.Feature.WRITE_BIGDECIMAL_AS_PLAIN);
    }

    @Bean
    LimitadorSolicitudes limitadorSolicitudes(LimiteSolicitudesProperties limites, Clock clock) {
        return new LimitadorSolicitudes(limites, clock);
    }
}
