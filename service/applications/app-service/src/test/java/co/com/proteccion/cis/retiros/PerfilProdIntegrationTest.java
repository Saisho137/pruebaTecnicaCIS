package co.com.proteccion.cis.retiros;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("prod")
class PerfilProdIntegrationTest extends PostgresDePrueba {

    @Autowired
    private WebTestClient http;

    @Test
    @DisplayName("Seguridad: con el perfil prod, Swagger UI y /v3/api-docs no responden")
    void sinSwagger() {
        http.get().uri("/v3/api-docs").exchange().expectStatus().isNotFound();
        http.get().uri("/swagger-ui.html").exchange().expectStatus().isNotFound();
        http.get()
                .uri("/webjars/swagger-ui/index.html")
                .exchange()
                .expectStatus()
                .isNotFound();
    }
}
