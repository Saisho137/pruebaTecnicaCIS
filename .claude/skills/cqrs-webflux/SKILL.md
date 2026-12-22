---
name: cqrs-webflux
description: CQRS reactivo en WebFlux para este servicio, de punta a punta: caso de uso, gateways por lado, adaptador R2DBC, migración Flyway, controlador, DTOs, envelope de respuesta e idempotencia. Úsala al crear o cambiar un endpoint, caso de uso, gateway, adaptador o migración, y al diagnosticar un pipeline Reactor que no se ejecuta, bloquea o pierde errores.
---

# CQRS en WebFlux: comando y consulta de punta a punta

Las reglas (módulos, CQRS, reactivo, dinero, seguridad, nombres) están en [CLAUDE.md](../../../CLAUDE.md) y en los ADR 0002 y 0003; esta skill dice cómo cumplirlas pieza por pieza. Construye de adentro hacia afuera y escribe cada prueba en rojo antes de su código. El código completo de cada pieza está en [ejemplos.md](ejemplos.md): ábrelo al escribir una pieza por primera vez o al dudar de una firma. Los nombres de los ejemplos son ilustrativos hasta que exista el código de R3.

## Recorrido

| Pieza            | Módulo                                            | Comando (`POST`)                                       | Consulta (`GET`)                                   | Prueba                    |
| ---------------- | ------------------------------------------------- | ------------------------------------------------------ | -------------------------------------------------- | ------------------------- |
| Modelo y gateway | `domain/model`                                    | `Simulacion`, `SimulacionCommandGateway`               | `SimulacionQueryGateway`                           | JUnit puro                |
| Caso de uso      | `domain/usecase`                                  | `SimularRetiroUseCase`                                 | `ConsultarSimulacionUseCase`                       | `StepVerifier` con dobles |
| Esquema          | `applications/app-service` (`db/migration`)       | `V{n}__crea_tabla_simulacion.sql`                      | —                                                  | Testcontainers            |
| Adaptador        | `infrastructure/driven-adapters/r2dbc-postgresql` | `SimulacionCommandAdapter` (`INSERT`)                  | `SimulacionQueryAdapter` (`SELECT` por id)         | Testcontainers + Verifier |
| Entrada          | `infrastructure/entry-points/reactive-web`        | `SimulacionCommandController` + `SimularRetiroRequest` | `SimulacionQueryController` + `SimulacionResponse` | `WebTestClient`           |
| Errores          | `infrastructure/entry-points/reactive-web`        | `GlobalExceptionHandler` (`@RestControllerAdvice`)     | ídem                                               | `WebTestClient`           |
| Wiring           | `applications/app-service`                        | `UseCasesConfig`                                       | ídem                                               | Contexto + e2e            |

Qué va en cada módulo y qué puede importar: skill `arquitectura-limpia`. Cómo escribir cada prueba (fixtures, contenedor compartido, ArchUnit): skill `pruebas-tdd`.

## Paso 1. Fijar el contrato

Toma de `spec/spec.md` la ruta, los campos JSON y sus validaciones (§3.1), la salida (§3.2) y los códigos con su estado HTTP (§5). Lo que la spec no fije (un código o campo nuevo del envelope, un header) se propone y se lleva a la spec con la skill `especificar-feature` antes de codificar.

Terminado: cada campo, código y estado HTTP que vas a escribir tiene su línea en la spec.

## Paso 2. Modelo y gateways (`domain/model`)

- Records inmutables: `SolicitudRetiro` (la entrada tal como llega, con `motivo` como `String` porque un motivo desconocido es R01, no 400), `ResultadoSimulacion` (código, monto, fecha de valoración) y `Simulacion` (id, solicitud, resultado, `fechaCreacion`).
- Un gateway por lado con solo los métodos que usa su caso de uso:

```java
public interface SimulacionCommandGateway { Mono<Void> guardar(Simulacion simulacion); }
public interface SimulacionQueryGateway { Mono<Simulacion> buscarPorId(UUID id); } // vacío si no existe
```

- Lo que corta el flujo sin código de resultado es una excepción de dominio con mensaje sin datos del afiliado: `SimulacionNoEncontradaException(id)`, `CalendarioNoDisponibleException`. R01–R04 son un `ResultadoSimulacion`, no excepciones.

Terminado: `domain/model` compila solo con `reactor-core` y cada método de gateway tiene un llamador.

## Paso 3. Casos de uso (`domain/usecase`)

```java
public Mono<Simulacion> simular(SolicitudRetiro solicitud) {
    return Mono.fromCallable(() -> politica.evaluar(solicitud))          // la excepción viaja como señal
            .map(r -> new Simulacion(generadorId.get(), solicitud, r, clock.instant()))
            .flatMap(s -> commandGateway.guardar(s).thenReturn(s));       // persistir es parte de la cadena
}

public Mono<Simulacion> consultar(UUID id) {
    return queryGateway.buscarPorId(id)
            .switchIfEmpty(Mono.error(() -> new SimulacionNoEncontradaException(id)));
}
```

- `PoliticaRetiro` es síncrona; `Mono.fromCallable` la mete en el pipeline. Si necesita el calendario, lo recibe por constructor como gateway del dominio.
- El id lo genera el caso de uso (ADR-0003) con un `Supplier<UUID>` inyectado, y la fecha sale del `Clock`: ambos se fijan en las pruebas.
- Constructor explícito, sin anotaciones de Spring; el registro va en `app-service` (Paso 8).

Terminado: una prueba `StepVerifier` por salida: simulación guardada (el doble del gateway recibió exactamente esa simulación), error de calendario sin llamada a `guardar`, consulta encontrada y consulta vacía que emite `SimulacionNoEncontradaException`.

## Paso 4. Migración Flyway

- Archivo nuevo `V{n}__<descripcion>.sql` en `applications/app-service/src/main/resources/db/migration`, con `n` siguiente al último. Un cambio de esquema va siempre en un script nuevo: Flyway valida el checksum de los aplicados.
- Tablas nuevas con `CREATE TABLE`; la ruta de migración no lleva `DROP`.
- Tipos y nulabilidad según el DDS (spec §3):

| Dato                          | PostgreSQL                 | Java en R2DBC                       |
| ----------------------------- | -------------------------- | ----------------------------------- |
| `id`                          | `uuid PRIMARY KEY`         | `UUID`                              |
| Fechas de negocio             | `date`                     | `LocalDate`                         |
| Montos `15P 2`                | `numeric(15,2)`            | `BigDecimal` escala 2               |
| Montos `13P 0`                | `numeric(13,0)`            | `BigDecimal` escala 0               |
| `motivo`, `codigo_resultado`  | `varchar(2)`, `varchar(3)` | `String`                            |
| `fecha_creacion`              | `timestamptz`              | `OffsetDateTime` ↔ `Instant` en UTC |
| `fecha_valoracion` (rechazos) | `date` nullable            | `null`                              |

- `NOT NULL` en todo lo obligatorio; `monto_solicitado` admite ≤ 0 porque R04 también se guarda (RN-11).

Terminado: la migración aplica sobre una base vacía en Testcontainers y cada columna tiene tipo, nulabilidad y origen en la spec.

## Paso 5. Adaptadores R2DBC (`r2dbc-postgresql`)

- Una clase `@Repository` por gateway, con `DatabaseClient` inyectado y el SQL en una constante con parámetros nombrados (`:id`). Cada valor entra por `bind`, sin excepción (CLAUDE.md, Seguridad).
- Valores que pueden ser nulos: `bind("fechaValoracion", Parameter.fromOrEmpty(valor, LocalDate.class))`, porque `bind` con `null` lanza excepción.
- Escritura: un `INSERT` con toda la simulación y `.then()`. La simulación es inmutable, así que el adaptador de comando solo inserta.
- Lectura: `SELECT` con columnas explícitas, `.map((row, meta) -> ...)` con `row.get("columna", Tipo.class)` y `.one()`, que queda vacío si no hay fila. El adaptador devuelve vacío y el caso de uso decide R99.

Terminado: prueba con Testcontainers (PostgreSQL 16) que inserta y relee una aprobada y una rechazada (con `fecha_valoracion` nula) comparando cada campo, escala de los montos incluida, y que lee un id inexistente como vacío.

## Paso 6. Entrada web (`reactive-web`)

- `SimularRetiroRequest`: record con una anotación por regla de spec §3.1: `@NotNull`, `@Pattern(regexp = "^[A-Z]{2}$")`, `@DecimalMin("0")`, `@Digits(integer = 13, fraction = 2)` o `fraction = 0`. `montoSolicitado` lleva `@Digits` sin `@DecimalMin`, porque ≤ 0 es R04. El request solo trae campos de entrada; `id` y la salida los pone el servicio.
- `SimulacionResponse`: record propio con un `de(Simulacion)`; el modelo de dominio no se serializa.
- Controlador con `@Valid @RequestBody` y `@PathVariable UUID id`:

```java
@PostMapping
public Mono<ResponseEntity<SimulacionResponse>> simular(@Valid @RequestBody SimularRetiroRequest request) {
    return simularRetiro.simular(request.aDominio())
            .map(s -> ResponseEntity.created(URI.create(BASE + "/" + s.id())).body(SimulacionResponse.de(s)));
}
```

- `Location` relativo, armado con la constante de la ruta y el id (así no depende del header `Host`).
- JSON: conserva la inclusión de `null` (la spec pide `fechaValoracion: null`) y activa `spring.jackson.generator.write-bigdecimal-as-plain: true` para que ningún monto salga en notación científica.

Terminado: `WebTestClient` cubre 201 con `Location` y cuerpo, 400 por campo faltante, patrón, decimales, precisión y JSON ilegible (sin llamada al caso de uso), 200 con la misma entrada y 404 R99.

## Paso 7. Errores → envelope (ADR-0004)

Toda respuesta usa `{codigo, descripcion, datos, errores}` (spec §3.2); los errores, los códigos de spec §3.3. Una sola fábrica de respuestas de error la usan dos piezas:

- `GlobalExceptionHandler` (`@RestControllerAdvice`): excepciones de los controladores.
- Un `WebExceptionHandler` de respaldo con orden alto (`FallbackWebExceptionHandler`): lo que no pasa por el advice, como los errores de un `WebFilter` (el de límites). En WebFlux 6.2 el advice sí atiende las rutas inexistentes (404) y el 405.

| Excepción                               | Estado    | `codigo`                                                                                    |
| --------------------------------------- | --------- | ------------------------------------------------------------------------------------------- |
| `WebExchangeBindException`              | 400       | `SOLICITUD_INVALIDA` + `errores` sin el valor rechazado                                     |
| `ServerWebInputException`               | 400       | `SOLICITUD_INVALIDA`                                                                        |
| `SimulacionNoEncontradaException`       | 404       | `R99`                                                                                       |
| `ClaveIdempotenciaReutilizadaException` | 422       | `CLAVE_IDEMPOTENCIA_REUTILIZADA`                                                            |
| `CalendarioNoDisponibleException`       | 422       | `CALENDARIO_NO_DISPONIBLE`                                                                  |
| Límite excedido (desde el `WebFilter`)  | 429       | `LIMITE_SOLICITUDES_EXCEDIDO` + `Retry-After`                                               |
| `ResponseStatusException`               | Su estado | 404, 405, 406, 413 (`PayloadTooLargeException`, cuerpo > 16 KB) y 415 con su código de §3.3 |
| `Exception`                             | 500       | `ERROR_INTERNO`; la traza va solo al log del servidor                                       |

`WebExchangeBindException` hereda de `ServerWebInputException`; Spring elige el handler más específico.

Terminado: cada fila tiene una prueba `WebTestClient` que verifica estado, `codigo`, `datos: null` y un cuerpo sin nombres de clase, SQL ni traza; y los 400 y 422 no dejan fila en la tabla (RN-11).

## Paso 8. Wiring y OpenAPI (`app-service`)

- `@Bean` para `Clock.systemUTC()`, `PoliticaRetiro` y cada caso de uso; adaptadores y controladores entran por el escaneo del paquete base.
- Conexión: `spring.r2dbc.*` para la app y `spring.flyway.url|user|password` (JDBC) para la migración, todo desde variables de entorno. El URL R2DBC usa el esquema `r2dbc:postgresql://`, distinto del JDBC.
- springdoc: `@Tag` en el controlador, `@Operation` y un `@ApiResponse` por estado (201, 400, 404, 422). En `application-prod.yml`, `springdoc.api-docs.enabled: false` y `springdoc.swagger-ui.enabled: false`.

Terminado: el contexto arranca con Testcontainers, una prueba e2e hace `POST` y luego `GET` sobre el `Location` y recibe la misma entrada y resultado, y con el perfil `prod` Swagger UI y `/v3/api-docs` no responden 200.

## Errores comunes en pipelines Reactor

Para diagnosticar, busca el síntoma y aplica la forma correcta.

| Síntoma                                                                 | Causa                                                             | Forma correcta                                                                                               |
| ----------------------------------------------------------------------- | ----------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------ |
| La fila nunca se guarda                                                 | `gateway.guardar(s);` suelto o dentro de `doOnNext`               | Encadénalo: `flatMap(s -> gateway.guardar(s).thenReturn(s))`; `doOnNext` solo para logging                   |
| `block()/blockFirst()/blockLast() are blocking, which is not supported` | `.block()` en código de producción                                | Devuelve el `Mono` y compón con `map`/`flatMap`; en pruebas, `StepVerifier`                                  |
| Errores que no llegan al cliente, orden impredecible                    | `subscribe()` dentro de un caso de uso o adaptador                | Retorna el publisher: WebFlux se suscribe                                                                    |
| Excepción que escapa al pipeline o efecto ejecutado al ensamblar        | `Mono.just(politica.evaluar(s))`, `Mono.just(valorNulo)`          | `Mono.fromCallable(...)`, `Mono.justOrEmpty(...)`, `Mono.defer(...)`                                         |
| Consulta alternativa que corre aunque haya valor                        | `switchIfEmpty(otraConsulta())` evalúa el argumento al ensamblar  | `switchIfEmpty(Mono.defer(() -> otraConsulta()))`, `Mono.error(() -> new X())`; valor fijo: `defaultIfEmpty` |
| R99 o 422 convertidos en 200 o 500                                      | `onErrorResume(e -> ...)` genérico                                | Filtra por tipo (`onErrorResume(Tipo.class, ...)`) o `onErrorMap`; el estado HTTP lo decide el advice        |
| `onErrorResume` que no captura                                          | Está antes del operador que falla                                 | Ubícalo después del operador cuyo error quieres tratar                                                       |
| `Mono<Mono<T>>`                                                         | `map` con una función que devuelve `Mono`                         | `flatMap`                                                                                                    |
| El valor desaparece tras guardar                                        | `.then()` donde se necesita el resultado                          | `thenReturn(valor)`                                                                                          |
| Latencia que crece con la carga                                         | JDBC, `Files`, `Thread.sleep` o HTTP síncrono dentro de la cadena | R2DBC; recursos fijos (CSV de festivos) cargados una vez al arrancar                                         |
| MDC o datos del request que se pierden                                  | `ThreadLocal` en código reactivo                                  | Reactor `Context` (`contextWrite`, `deferContextual`); la propagación a MDC se configura aparte (verificar)  |
| Petición colgada                                                        | Dependencia externa sin límite                                    | `.timeout(...)` después de la operación que fija estado, para no cortarla a medias                           |
