# ADR-0002: Estructura del servicio con el scaffold de Bancolombia sobre Maven multi-módulo y WebFlux

- Estado: Aceptado
- Fecha: 2026-12-22

## Contexto

El reto exige:

- Clean Architecture, CQRS y un dominio sin dependencias de framework.
- Spring Boot 3 con Java 21.
- Que `cd service && mvn -B verify` siga funcionando, igual que el CI.

El esqueleto entregado es un solo módulo organizado por paquetes, así que la regla de dependencias depende solo de la disciplina del equipo. El scaffold de Bancolombia es el estándar de Clean Architecture en el sector. Su plugin solo funciona con Gradle: la última versión sobre Spring Boot 3 es la v3.28.0, y desde la v4.0.0 pasa a Spring Boot 4 con Java 25.

## Decisión

1. Se clona la estructura de carpetas del scaffold reactivo, sin usar el plugin, como un proyecto Maven multi-módulo con `pom.xml` padre en `service/`:
   - `domain/model`: entidades, value objects, política de retiro y gateways (interfaces).
   - `domain/usecase`: casos de uso, separados en comando y consulta.
   - `infrastructure/entry-points/reactive-web`: controladores, DTOs, validación y errores.
   - `infrastructure/driven-adapters/r2dbc-postgresql`: persistencia.
   - `infrastructure/driven-adapters/calendario-festivos`: calendario de festivos.
   - `applications/app-service`: `main`, configuración y ensamblado.
2. Las dependencias entre módulos las fuerza el build:
   - `model` no depende de ningún módulo y solo usa `reactor-core`.
   - `usecase` depende solo de `model`.
   - Los adaptadores dependen de `model`.
   - Solo `app-service` los conoce a todos.
   - Si el dominio importa algo de afuera, no compila.
3. Además, una prueba ArchUnit en `app-service` verifica que no haya `org.springframework..` en el dominio y que ningún adaptador dependa de otro. Cumple el papel del `validateStructure` del plugin.
4. Stack:
   - Spring Boot 3.5.x, Java 21, Maven Wrapper.
   - Spring WebFlux con `@RestController` reactivos.
   - Records de Java en lugar de Lombok.
   - Paquete base `co.com.proteccion.cis.retiros`.
5. API documentada con OpenAPI y Swagger UI (`springdoc-openapi-starter-webflux-ui`), que se desactiva en el perfil prod.

## Alternativas descartadas

- Plugin del scaffold con Gradle (v3.28.0): rompe el contrato Maven del kit (requisitos, comando de arranque y CI), y la línea v3 ya no evoluciona.
- Un solo módulo organizado por paquetes: nada impide en compilación que el dominio importe infraestructura.
- Routers funcionales de WebFlux, que son el default del scaffold: springdoc los documenta solo con `@RouterOperation` escritos a mano, lo que es más código para el mismo resultado.
- Spring MVC: se prefiere el modelo reactivo del scaffold, no bloqueante de punta a punta.

## Consecuencias

- La inversión de dependencias se verifica en compilación y en pruebas, no por revisión manual.
- El comando del README y el CI no cambian. Solo cambia la ruta del reporte de JaCoCo, que pasa a ser agregado.
- `reactor-core` entra al dominio para firmar los gateways (`Mono`/`Flux`). Es una librería, no un framework; la política de cálculo sigue siendo pura y síncrona.
- Hay más `pom.xml` que mantener.
- El PR `feature/auditoria-simulaciones` queda sobre las rutas del esqueleto anterior.
