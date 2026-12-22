# Ejemplos de código: comando y consulta

Código ilustrativo para los pasos de [SKILL.md](SKILL.md). Paquetes al estilo del scaffold bajo `co.com.proteccion.cis.retiros` (`model.simulacion`, `model.simulacion.gateways`, `usecase.simularretiro`, `api`, `r2dbc`, `config`); imports omitidos salvo los que no son obvios. Si el código real ya fijó otro nombre o firma, manda el código.

## Modelo y excepciones (`domain/model`)

```java
public record SolicitudRetiro(
        LocalDate fechaRadicacion,
        String motivo, // texto tal como llega: un motivo desconocido es R01, no 400
        LocalDate fechaAfiliacion,
        BigDecimal saldoDisponible,
        BigDecimal valorEmbargos,
        BigDecimal valorMatricula,
        BigDecimal montoSolicitado) {}

public record ResultadoSimulacion(CodigoResultado codigo, BigDecimal montoAprobado, LocalDate fechaValoracion) {}

public record Simulacion(UUID id, SolicitudRetiro solicitud, ResultadoSimulacion resultado, Instant fechaCreacion) {}

public class SimulacionNoEncontradaException extends RuntimeException {
    public SimulacionNoEncontradaException(UUID id) {
        super("Simulación no encontrada: " + id); // solo el id, nunca montos
    }
}
```

## Casos de uso (`domain/usecase`)

```java
public class SimularRetiroUseCase {
    private final PoliticaRetiro politica;
    private final SimulacionCommandGateway commandGateway;
    private final Clock clock;
    private final Supplier<UUID> generadorId;

    public SimularRetiroUseCase(
            PoliticaRetiro politica, SimulacionCommandGateway commandGateway, Clock clock, Supplier<UUID> generadorId) {
        this.politica = politica;
        this.commandGateway = commandGateway;
        this.clock = clock;
        this.generadorId = generadorId;
    }

    public Mono<Simulacion> simular(SolicitudRetiro solicitud) {
        return Mono.fromCallable(() -> politica.evaluar(solicitud))
                .map(resultado -> new Simulacion(generadorId.get(), solicitud, resultado, clock.instant()))
                .flatMap(simulacion -> commandGateway.guardar(simulacion).thenReturn(simulacion));
    }
}

public class ConsultarSimulacionUseCase {
    private final SimulacionQueryGateway queryGateway;

    public ConsultarSimulacionUseCase(SimulacionQueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    public Mono<Simulacion> consultar(UUID id) {
        return queryGateway.buscarPorId(id)
                .switchIfEmpty(Mono.error(() -> new SimulacionNoEncontradaException(id)));
    }
}
```

## Migración (`applications/app-service/src/main/resources/db/migration`)

`V1__esquema_inicial.sql` ya existe en el esqueleto, así que la tabla entra en `V2__crea_tabla_simulacion.sql` (o el siguiente número libre):

```sql
CREATE TABLE simulacion (
    id               UUID          PRIMARY KEY,
    fecha_radicacion DATE          NOT NULL,
    motivo           VARCHAR(2)    NOT NULL,
    fecha_afiliacion DATE          NOT NULL,
    saldo_disponible NUMERIC(15,2) NOT NULL,
    valor_embargos   NUMERIC(15,2) NOT NULL,
    valor_matricula  NUMERIC(13,0) NOT NULL,
    monto_solicitado NUMERIC(13,0) NOT NULL,
    codigo_resultado VARCHAR(3)    NOT NULL,
    monto_aprobado   NUMERIC(13,0) NOT NULL,
    fecha_valoracion DATE,
    fecha_creacion   TIMESTAMPTZ   NOT NULL
);
```

## Adaptadores (`infrastructure/driven-adapters/r2dbc-postgresql`)

```java
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.r2dbc.core.Parameter;

@Repository
public class SimulacionCommandAdapter implements SimulacionCommandGateway {
    private static final String INSERT = """
            INSERT INTO simulacion (id, fecha_radicacion, motivo, fecha_afiliacion, saldo_disponible,
                valor_embargos, valor_matricula, monto_solicitado, codigo_resultado, monto_aprobado,
                fecha_valoracion, fecha_creacion)
            VALUES (:id, :fechaRadicacion, :motivo, :fechaAfiliacion, :saldoDisponible,
                :valorEmbargos, :valorMatricula, :montoSolicitado, :codigoResultado, :montoAprobado,
                :fechaValoracion, :fechaCreacion)
            """;

    private final DatabaseClient db;

    public SimulacionCommandAdapter(DatabaseClient db) {
        this.db = db;
    }

    @Override
    public Mono<Void> guardar(Simulacion s) {
        var e = s.solicitud();
        var r = s.resultado();
        return db.sql(INSERT)
                .bind("id", s.id())
                .bind("fechaRadicacion", e.fechaRadicacion())
                .bind("motivo", e.motivo())
                .bind("fechaAfiliacion", e.fechaAfiliacion())
                .bind("saldoDisponible", e.saldoDisponible())
                .bind("valorEmbargos", e.valorEmbargos())
                .bind("valorMatricula", e.valorMatricula())
                .bind("montoSolicitado", e.montoSolicitado())
                .bind("codigoResultado", r.codigo().name())
                .bind("montoAprobado", r.montoAprobado())
                .bind("fechaValoracion", Parameter.fromOrEmpty(r.fechaValoracion(), LocalDate.class))
                .bind("fechaCreacion", s.fechaCreacion().atOffset(ZoneOffset.UTC))
                .then();
    }
}
```

```java
import io.r2dbc.spi.Row;
import io.r2dbc.spi.RowMetadata;

@Repository
public class SimulacionQueryAdapter implements SimulacionQueryGateway {
    private static final String POR_ID = """
            SELECT id, fecha_radicacion, motivo, fecha_afiliacion, saldo_disponible, valor_embargos,
                   valor_matricula, monto_solicitado, codigo_resultado, monto_aprobado,
                   fecha_valoracion, fecha_creacion
            FROM simulacion
            WHERE id = :id
            """;

    private final DatabaseClient db;

    public SimulacionQueryAdapter(DatabaseClient db) {
        this.db = db;
    }

    @Override
    public Mono<Simulacion> buscarPorId(UUID id) {
        return db.sql(POR_ID).bind("id", id).map(SimulacionQueryAdapter::aSimulacion).one();
    }

    private static Simulacion aSimulacion(Row row, RowMetadata meta) {
        var solicitud = new SolicitudRetiro(
                row.get("fecha_radicacion", LocalDate.class),
                row.get("motivo", String.class),
                row.get("fecha_afiliacion", LocalDate.class),
                row.get("saldo_disponible", BigDecimal.class),
                row.get("valor_embargos", BigDecimal.class),
                row.get("valor_matricula", BigDecimal.class),
                row.get("monto_solicitado", BigDecimal.class));
        var resultado = new ResultadoSimulacion(
                CodigoResultado.valueOf(row.get("codigo_resultado", String.class)),
                row.get("monto_aprobado", BigDecimal.class),
                row.get("fecha_valoracion", LocalDate.class)); // null en los rechazos
        return new Simulacion(
                row.get("id", UUID.class),
                solicitud,
                resultado,
                row.get("fecha_creacion", OffsetDateTime.class).toInstant());
    }
}
```

## DTOs (`infrastructure/entry-points/reactive-web`)

```java
public record SimularRetiroRequest(
        @NotNull LocalDate fechaRadicacion,
        @NotNull @Pattern(regexp = "^[A-Z]{2}$") String motivo,
        @NotNull LocalDate fechaAfiliacion,
        @NotNull @DecimalMin("0") @Digits(integer = 13, fraction = 2) BigDecimal saldoDisponible,
        @NotNull @DecimalMin("0") @Digits(integer = 13, fraction = 2) BigDecimal valorEmbargos,
        @NotNull @DecimalMin("0") @Digits(integer = 13, fraction = 0) BigDecimal valorMatricula,
        @NotNull @Digits(integer = 13, fraction = 0) BigDecimal montoSolicitado) { // ≤ 0 es R04, no 400

    public SolicitudRetiro aDominio() {
        return new SolicitudRetiro(fechaRadicacion, motivo, fechaAfiliacion, saldoDisponible, valorEmbargos,
                valorMatricula, montoSolicitado);
    }
}
```

`SimulacionResponse` es un record con los campos de entrada y salida que fije la spec (§3.2), `descripcion` derivada de `CodigoResultado` y un `static SimulacionResponse de(Simulacion s)`.

## Controladores (uno por lado)

```java
@RestController
@RequestMapping(SimulacionApi.BASE)
@Tag(name = "Simulaciones de retiro parcial")
public class SimulacionCommandController {
    private final SimularRetiroUseCase simularRetiro;

    public SimulacionCommandController(SimularRetiroUseCase simularRetiro) {
        this.simularRetiro = simularRetiro;
    }

    @PostMapping
    @Operation(summary = "Simula un retiro parcial y guarda la simulación")
    @ApiResponse(responseCode = "201", description = "Simulación creada, aprobada o rechazada (A00–R04)")
    @ApiResponse(responseCode = "400", description = "Entrada inválida")
    @ApiResponse(responseCode = "422", description = "Calendario de festivos sin cobertura")
    public Mono<ResponseEntity<SimulacionResponse>> simular(@Valid @RequestBody SimularRetiroRequest request) {
        return simularRetiro.simular(request.aDominio())
                .map(s -> ResponseEntity.created(URI.create(SimulacionApi.BASE + "/" + s.id()))
                        .body(SimulacionResponse.de(s)));
    }
}

@RestController
@RequestMapping(SimulacionApi.BASE)
@Tag(name = "Simulaciones de retiro parcial")
public class SimulacionQueryController {
    private final ConsultarSimulacionUseCase consultarSimulacion;

    public SimulacionQueryController(ConsultarSimulacionUseCase consultarSimulacion) {
        this.consultarSimulacion = consultarSimulacion;
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulta una simulación guardada")
    @ApiResponse(responseCode = "200", description = "Simulación encontrada")
    @ApiResponse(responseCode = "404", description = "R99: la simulación no existe")
    public Mono<SimulacionResponse> consultar(@PathVariable UUID id) {
        return consultarSimulacion.consultar(id).map(SimulacionResponse::de);
    }
}
```

`SimulacionApi.BASE` es una constante compartida (`"/api/v1/retiros-parciales/simulaciones"`) en el paquete `api`.

## Manejo de errores

El nombre de la propiedad `codigo` es una propuesta: fíjalo en la spec (Paso 1).

```java
@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(WebExchangeBindException.class)
    ProblemDetail validacion(WebExchangeBindException ex) {
        var pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "La solicitud tiene campos inválidos");
        pd.setProperty("errores", ex.getFieldErrors().stream()
                .map(f -> Map.of("campo", f.getField(), "mensaje", String.valueOf(f.getDefaultMessage())))
                .toList());
        return pd;
    }

    @ExceptionHandler(ServerWebInputException.class)
    ProblemDetail entradaIlegible(ServerWebInputException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "El cuerpo o los parámetros no se pueden leer");
    }

    @ExceptionHandler(SimulacionNoEncontradaException.class)
    ProblemDetail noEncontrada(SimulacionNoEncontradaException ex) {
        var pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "La simulación no existe");
        pd.setProperty("codigo", "R99");
        return pd;
    }

    @ExceptionHandler(CalendarioNoDisponibleException.class)
    ProblemDetail calendario(CalendarioNoDisponibleException ex) {
        var pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNPROCESSABLE_ENTITY, "No hay calendario de festivos para la fecha solicitada");
        pd.setProperty("codigo", "CALENDARIO_NO_DISPONIBLE");
        return pd;
    }

    @ExceptionHandler(ResponseStatusException.class)
    ProblemDetail estado(ResponseStatusException ex) {
        return ProblemDetail.forStatus(ex.getStatusCode());
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail inesperado(Exception ex) {
        log.error("Error no controlado", ex);
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Error interno");
    }
}
```

## Wiring y configuración (`applications/app-service`)

```java
@Configuration
public class UseCasesConfig {
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    SimularRetiroUseCase simularRetiroUseCase(PoliticaRetiro politica, SimulacionCommandGateway gateway, Clock clock) {
        return new SimularRetiroUseCase(politica, gateway, clock, UUID::randomUUID);
    }

    @Bean
    ConsultarSimulacionUseCase consultarSimulacionUseCase(SimulacionQueryGateway gateway) {
        return new ConsultarSimulacionUseCase(gateway);
    }
}
```

```yaml
# application.yml (nombres de variables ilustrativos: alinéalos con .env.example)
spring:
  r2dbc:
    url: ${R2DBC_URL} # r2dbc:postgresql://localhost:5432/retiros
    username: ${DB_USER}
    password: ${DB_PASSWORD}
  flyway:
    url: ${DB_URL} # jdbc:postgresql://localhost:5432/retiros
    user: ${DB_USER}
    password: ${DB_PASSWORD}
  jackson:
    generator:
      write-bigdecimal-as-plain: true
---
# application-prod.yml
springdoc:
  api-docs:
    enabled: false
  swagger-ui:
    enabled: false
```

Dependencias a verificar al montar los `pom.xml` (versiones gestionadas por el BOM de Spring Boot salvo springdoc):

- `reactive-web`: `spring-boot-starter-webflux`, `spring-boot-starter-validation` y `springdoc-openapi-starter-webflux-ui` (línea 2.8.x para Boot 3.5; confirmar la versión compatible).
- `r2dbc-postgresql`: `spring-boot-starter-data-r2dbc` (solo por `DatabaseClient`, sin repositorios de Spring Data) y `org.postgresql:r2dbc-postgresql` en runtime.
- `app-service`: `flyway-core`, `flyway-database-postgresql` y `org.postgresql:postgresql` en runtime. Comprobar si Flyway arranca sin un `DataSource` de la app solo con `spring.flyway.url`; si pide `spring-jdbc`, agrégalo sin crear un `DataSource` para la aplicación.
