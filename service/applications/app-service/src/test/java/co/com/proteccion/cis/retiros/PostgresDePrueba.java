package co.com.proteccion.cis.retiros;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

/** Un solo PostgreSQL 16 para todas las pruebas de contexto (patrón singleton; Ryuk lo detiene al final). */
abstract class PostgresDePrueba {

    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void conexion(DynamicPropertyRegistry propiedades) {
        propiedades.add(
                "spring.r2dbc.url",
                () -> "r2dbc:postgresql://%s:%d/%s"
                        .formatted(POSTGRES.getHost(), POSTGRES.getFirstMappedPort(), POSTGRES.getDatabaseName()));
        propiedades.add("spring.r2dbc.username", POSTGRES::getUsername);
        propiedades.add("spring.r2dbc.password", POSTGRES::getPassword);
        propiedades.add("spring.flyway.url", POSTGRES::getJdbcUrl);
        propiedades.add("spring.flyway.user", POSTGRES::getUsername);
        propiedades.add("spring.flyway.password", POSTGRES::getPassword);
    }
}
