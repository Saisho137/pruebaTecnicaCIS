package co.com.proteccion.cis.retiros;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Punto de entrada del microservicio de simulación de retiro parcial de cesantías.
 */
@SpringBootApplication
public class RetirosParcialesApplication {

    public static void main(String[] args) {
        SpringApplication.run(RetirosParcialesApplication.class, args);
    }
}
