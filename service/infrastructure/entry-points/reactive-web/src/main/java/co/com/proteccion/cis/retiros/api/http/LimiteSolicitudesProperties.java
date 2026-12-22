package co.com.proteccion.cis.retiros.api.http;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Límite de solicitudes por cliente (ADR-0005), validado al arrancar: un valor inválido impide levantar el servicio.
 *
 * @param porVentana solicitudes permitidas por cliente en cada ventana
 * @param ventana duración de la ventana fija
 * @param maxClientes clientes rastreados a la vez; acota la memoria del contador
 */
@Validated
@ConfigurationProperties("retiros.limite-solicitudes")
public record LimiteSolicitudesProperties(
        @DefaultValue("120") @Positive int porVentana,
        @DefaultValue("1m") @NotNull Duration ventana,
        @DefaultValue("10000") @Positive int maxClientes) {}
