# Referencia: arquitectura limpia del servicio

Snippets ilustrativos con los nombres del plan; ajusta campos y columnas a lo que diga la spec en R3. Versiones: las gestiona el `pom.xml` padre (BOM de Spring Boot y `<dependencyManagement>`).

## §1. Dependencias por módulo

| Módulo                | `<dependencies>` de compilación                                                                                                                    |
| --------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------- |
| `domain/model`        | `io.projectreactor:reactor-core`                                                                                                                   |
| `domain/usecase`      | `model`                                                                                                                                            |
| `reactive-web`        | `model`, `usecase`, `spring-boot-starter-webflux`, `spring-boot-starter-validation`, `springdoc-openapi-starter-webflux-ui`                        |
| `r2dbc-postgresql`    | `model`, `spring-boot-starter-data-r2dbc`, `org.postgresql:r2dbc-postgresql`                                                                       |
| `calendario-festivos` | `model`, `spring-context` (para `@Component`)                                                                                                      |
| `app-service`         | los cinco módulos, `spring-boot-starter-actuator`, `flyway-core`, `flyway-database-postgresql`, `org.postgresql:postgresql` (runtime, solo Flyway) |

Pruebas: `reactor-test`, JUnit 5 y AssertJ en todos; `spring-boot-starter-test` y Testcontainers fuera del dominio; `archunit-junit5` solo en `app-service`. El dominio prueba sin Spring.

```xml
<!-- domain/usecase/pom.xml -->
<dependencies>
  <dependency>
    <groupId>co.com.proteccion.cis</groupId>
    <artifactId>model</artifactId>
    <version>${project.version}</version>
  </dependency>
  <dependency>
    <groupId>io.projectreactor</groupId>
    <artifactId>reactor-test</artifactId>
    <scope>test</scope>
  </dependency>
</dependencies>
```

`spring-boot-maven-plugin` (repackage) va solo en `app-service`; los demás módulos se empaquetan como jar plano para que se puedan consumir.

## §2. Prueba ArchUnit

`applications/app-service/src/test/java/co/com/proteccion/cis/retiros/ArquitecturaTest.java`:

```java
@AnalyzeClasses(packages = ArquitecturaTest.BASE, importOptions = ImportOption.DoNotIncludeTests.class)
class ArquitecturaTest {

  static final String BASE = "co.com.proteccion.cis.retiros";
  private static final String MODEL = BASE + ".model..";
  private static final String USECASE = BASE + ".usecase..";
  private static final String API = BASE + ".api..";
  private static final String R2DBC = BASE + ".r2dbc..";
  private static final String CALENDARIO = BASE + ".calendario..";

  @ArchTest
  static final ArchRule dominioSoloDependeDeJavaYReactor = classes()
      .that().resideInAnyPackage(MODEL, USECASE)
      .should().onlyDependOnClassesThat()
      .resideInAnyPackage("java..", "reactor..", "org.reactivestreams..", MODEL, USECASE);

  @ArchTest
  static final ArchRule modelNoConoceCasosDeUso =
      noClasses().that().resideInAPackage(MODEL).should().dependOnClassesThat().resideInAPackage(USECASE);

  @ArchTest
  static final ArchRule adaptadoresSoloConocenElModelo = noClasses()
      .that().resideInAnyPackage(R2DBC, CALENDARIO)
      .should().dependOnClassesThat().resideInAnyPackage(USECASE, API);

  @ArchTest
  static final ArchRule r2dbcNoConoceCalendario =
      noClasses().that().resideInAPackage(R2DBC).should().dependOnClassesThat().resideInAPackage(CALENDARIO);

  @ArchTest
  static final ArchRule calendarioNoConoceR2dbc =
      noClasses().that().resideInAPackage(CALENDARIO).should().dependOnClassesThat().resideInAPackage(R2DBC);

  @ArchTest
  static final ArchRule controladoresSoloHablanConCasosDeUso = noClasses()
      .that().resideInAPackage(API)
      .should().dependOnClassesThat().resideInAnyPackage(BASE + ".model..gateways..", R2DBC, CALENDARIO);

  @ArchTest
  static final ArchRule gatewaysSonInterfacesDelModelo = classes()
      .that().haveSimpleNameEndingWith("Gateway")
      .should().resideInAPackage(BASE + ".model..gateways..").andShould().beInterfaces();

  @ArchTest
  static final ArchRule casosDeUsoEnSuModulo = classes()
      .that().haveSimpleNameEndingWith("UseCase")
      .should().resideInAPackage(USECASE);

  @ArchTest
  static final ArchRule consultasNoUsanComandos = noClasses()
      .that().haveSimpleNameEndingWith("UseCase").and().haveSimpleNameStartingWith("Consultar")
      .should().dependOnClassesThat().haveSimpleNameEndingWith("CommandGateway");
}
```

Trampas:

- **Jars del reactor.** En `verify`, Maven pone los módulos hermanos en el classpath de `app-service` como jars. Con `ImportOption.DoNotIncludeJars` la prueba no ve el dominio y pasa en vacío: importa solo con `DoNotIncludeTests`.
- **Reglas vacías.** ArchUnit falla una regla cuyo `that()` no encuentra clases (`failOnEmptyShould`). Mientras una pieza no exista, marca esa regla con `.allowEmptyShould(true)` y quítalo en el commit que crea la pieza; el resto de reglas sigue estricto.

## §3. Plantillas por capa

Modelo (`domain/model`, `….model.simulacion`):

```java
public record Simulacion(
    UUID id, SolicitudRetiro solicitud, CodigoResultado codigo,
    BigDecimal montoAprobado, LocalDate fechaValoracion, Instant creadaEn) {

  public Simulacion {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(codigo, "codigo");
    Objects.requireNonNull(montoAprobado, "montoAprobado");
  }
}
```

Gateways (`….model.simulacion.gateways`), uno por lado:

```java
public interface SimulacionCommandGateway {
  Mono<Simulacion> guardar(Simulacion simulacion);
}

public interface SimulacionQueryGateway {
  Mono<Simulacion> buscarPorId(UUID id); // Mono.empty() si no existe
}
```

Caso de uso (`domain/usecase`, `….usecase.simularretiro`). El `id` lo genera el caso de uso (ADR-0003):

```java
public final class SimularRetiroUseCase {

  private final PoliticaRetiro politica;
  private final SimulacionCommandGateway simulaciones;
  private final Clock clock;

  public SimularRetiroUseCase(PoliticaRetiro politica, SimulacionCommandGateway simulaciones, Clock clock) {
    this.politica = politica;
    this.simulaciones = simulaciones;
    this.clock = clock;
  }

  public Mono<Simulacion> simular(SolicitudRetiro solicitud) {
    return Mono.fromCallable(() -> politica.evaluar(solicitud))
        .map(resultado -> resultado.aSimulacion(UUID.randomUUID(), solicitud, Instant.now(clock)))
        .flatMap(simulaciones::guardar);
  }
}
```

Adaptador (`r2dbc-postgresql`, `….r2dbc.simulacion`). Columnas ilustrativas; el esquema real sale de la migración:

```java
@Repository
class SimulacionCommandAdapter implements SimulacionCommandGateway {

  private static final String INSERT = """
      INSERT INTO simulacion (id, codigo_resultado, monto_aprobado, fecha_valoracion, creada_en)
      VALUES (:id, :codigo, :monto, :fecha, :creadaEn)
      """;

  private final DatabaseClient db;

  SimulacionCommandAdapter(DatabaseClient db) {
    this.db = db;
  }

  @Override
  public Mono<Simulacion> guardar(Simulacion s) {
    var spec = db.sql(INSERT)
        .bind("id", s.id())
        .bind("codigo", s.codigo().name())
        .bind("monto", s.montoAprobado())
        .bind("creadaEn", s.creadaEn());
    spec = s.fechaValoracion() == null
        ? spec.bindNull("fecha", LocalDate.class)
        : spec.bind("fecha", s.fechaValoracion());
    return spec.fetch().rowsUpdated().thenReturn(s);
  }
}
```

`bind(nombre, null)` lanza excepción: un valor que puede faltar va con `bindNull(nombre, Tipo.class)`.

Entry point (`reactive-web`, `….api.simulacion`):

```java
@RestController
@RequestMapping("/api/v1/retiros-parciales/simulaciones")
class SimulacionCommandController {

  private final SimularRetiroUseCase simularRetiro;

  SimulacionCommandController(SimularRetiroUseCase simularRetiro) {
    this.simularRetiro = simularRetiro;
  }

  @PostMapping
  Mono<ResponseEntity<SimulacionResponse>> simular(@Valid @RequestBody SimularRetiroRequest request) {
    return simularRetiro.simular(request.aDominio())
        .map(s -> ResponseEntity.created(URI.create("/api/v1/retiros-parciales/simulaciones/" + s.id()))
            .body(SimulacionResponse.desde(s)));
  }
}
```

Wiring (`app-service`, `….config`):

```java
@Configuration
class UseCasesConfig {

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
      PoliticaRetiro politica, SimulacionCommandGateway simulaciones, Clock clock) {
    return new SimularRetiroUseCase(politica, simulaciones, clock);
  }
}
```

## §4. Migrar estructura plana

| Origen                                  | Destino                                                                     |
| --------------------------------------- | --------------------------------------------------------------------------- |
| `@Service` con reglas de negocio        | Política o value object en `model` + caso de uso que orquesta               |
| `domain/port` o interfaces en `usecase` | Gateway en `model.<agregado>.gateways`, partido por lado (comando/consulta) |
| Repositorio o acceso a datos            | Adaptador en `r2dbc-postgresql` que implementa el gateway                   |
| Entidad compartida por todas las capas  | `record` de dominio + DTO en `api` + fila privada en el adaptador           |
| Controlador que llama al repositorio    | Controlador que llama al caso de uso                                        |
| Literal de negocio repetido entre capas | `enum` o constante en `model`, usada desde todas las capas                  |
| JDBC bloqueante en la cadena            | `DatabaseClient` (ADR-0003)                                                 |

Orden: mueve primero lo que no depende de nada (modelo), luego gateways, casos de uso, adaptadores y entry point; compila al final de cada capa.

La migración conserva el comportamiento: mismo contrato HTTP, mismo esquema de base y mismas aserciones en las pruebas existentes. Una mejora o una regla nueva va en un commit aparte, después de la migración.

Terminado: cada archivo del origen tiene destino en la tabla (o se borró con motivo), las pruebas existentes pasan sin cambiar sus aserciones, la prueba ArchUnit de §2 entra en el mismo PR y `verify` está en verde.
