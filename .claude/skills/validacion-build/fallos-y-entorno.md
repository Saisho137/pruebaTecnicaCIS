# Fallos del build, trampas de entorno y CI

Consulta este archivo desde el Paso 5 de [SKILL.md](SKILL.md). Primero descarta el entorno (sección 3): esos fallos no se arreglan tocando código.

## 1. Fallos del build

| Fallo                     | Cómo se ve                                                                               | Qué hacer                                                                                                                                                                                     |
| ------------------------- | ---------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Spotless                  | `spotless:check` lista archivos con violaciones de formato                               | `./mvnw -B spotless:apply` y repite. Si persiste, el código no parsea: es un error de compilación                                                                                             |
| Checkstyle                | `You have N Checkstyle violations`, con archivo, línea y regla                           | Corrige el código: quita el import sin usar o con comodín, cambia `System.out` por el logger, extrae métodos si el método es largo                                                            |
| Enforcer de versiones     | `RequireJavaVersion` o `RequireMavenVersion` failed                                      | Es el entorno: sección 3 (JDK o Maven)                                                                                                                                                        |
| Enforcer de convergencia  | `DependencyConvergence` con varias rutas a la misma dependencia                          | `./mvnw -B dependency:tree -Dincludes=<groupId>:<artifactId>` para ver quién la trae; fija la versión en `dependencyManagement` del pom padre o excluye la transitiva, prefiriendo la del BOM |
| Compilación               | `COMPILATION ERROR` con archivo y línea                                                  | Corrige el código. `release version 21 not supported` es JDK equivocado. Un import de Spring en `domain/*` que no compila es la regla de dependencias de ADR-0002: mueve el código a su capa  |
| Prueba                    | `Tests run: X, Failures: Y, Errors: Z`; detalle en `target/surefire-reports/` del módulo | Decide con la `RN-xx` de la spec si el defecto está en el código o en la prueba. Si es la paridad, usa la skill `paridad-golden`                                                              |
| Contexto de Spring        | `Failed to load ApplicationContext` o `APPLICATION FAILED TO START`                      | Lee `Description:`/`Action:` y el `Caused by:` más profundo; sección 2                                                                                                                        |
| JaCoCo                    | `Rule violated for ...: ... covered ratio is X, but expected minimum is Y`               | Abre `target/site/jacoco/index.html` del módulo (o el reporte agregado) y escribe pruebas para la lógica sin cubrir, nombrando su `RN-xx`                                                     |
| ArchUnit                  | `Architecture Violation ... Rule '...' was violated (N times)`, con clase y dependencia  | Mueve la clase o invierte la dependencia: gateway en el dominio, implementación en el adaptador                                                                                               |
| Testcontainers sin Docker | `Could not find a valid Docker environment`, o timeout esperando el contenedor           | Es el entorno: sección 3 (Docker)                                                                                                                                                             |
| Dependencia no resuelta   | `Could not resolve dependencies` o `Could not transfer artifact`                         | Red o caché `~/.m2` (sección 3). Si la versión no existe en Maven Central, revierte a una publicada                                                                                           |

## 2. Errores de contexto de Spring Boot 3

Aparecen al arrancar o en pruebas que levantan contexto (`@SpringBootTest`, `@WebFluxTest`, `@DataR2dbcTest`).

| Síntoma                                                                                    | Causa probable                                                                                         | Corrección                                                                                                                                                   |
| ------------------------------------------------------------------------------------------ | ------------------------------------------------------------------------------------------------------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `Failed to bind properties under '...'`                                                    | Propiedad con nombre o tipo equivocado, o que no cumple su validación                                  | Corrige la clave en `application.yml` y en cada perfil, incluido el de pruebas. Si no sabes el nombre correcto, consulta la documentación de Spring Boot 3.5 |
| `Field ... must not be null` o `IllegalStateException` desde un `@ConfigurationProperties` | Falta una propiedad obligatoria                                                                        | Agrégala. Si es una credencial, va por variable de entorno con su entrada en `.env.example`                                                                  |
| `Parameter N of constructor in ... required a bean of type '...' that could not be found`  | Falta el adaptador que implementa un gateway o su paquete queda fuera del escaneo de `app-service`     | Implementa el adaptador bajo `co.com.proteccion.cis.retiros` con su anotación de Spring                                                                      |
| `The bean '...' could not be registered. A bean with that name has already been defined`   | Dos configuraciones definen el mismo bean, o el tuyo duplica uno de un starter                         | Elimina el duplicado o renómbralo                                                                                                                            |
| `Unsupported Database: PostgreSQL ...` en Flyway                                           | Flyway 10+ separó el soporte de cada base en módulos                                                   | Declara `org.flywaydb:flyway-database-postgresql`, sin versión, junto a `flyway-core`                                                                        |
| Flyway con conexión rechazada                                                              | La URL JDBC de Flyway apunta a una base que no está arriba                                             | En local, `docker compose up -d`. En pruebas, toma la URL del contenedor de Testcontainers                                                                   |
| Nombre de parámetro no disponible por reflexión                                            | Desde Spring Boot 3.2 los nombres ya no se infieren del bytecode y el módulo compila sin `-parameters` | Activa `-parameters` en el `maven-compiler-plugin` del pom padre (`spring-boot-starter-parent` ya lo hace; revisa que el módulo lo herede)                   |
| `Web server failed to start. Port ... was already in use`                                  | Otra instancia u otro proceso en el puerto                                                             | Detén la instancia que iniciaste; si no es tuya, pídeselo a la persona. Las pruebas con `WebTestClient` usan puerto aleatorio                                |
| `NoSuchMethodError` o `ClassNotFoundException` en Spring, Reactor, Netty o Jackson         | Una versión fijada a mano pisa la del BOM de Spring Boot                                               | Quita la versión explícita y confirma con `dependency:tree -Dincludes=...`                                                                                   |
| `SLF4J: ... Defaulting to no-operation (NOP) logger`                                       | Un `slf4j-api` 1.x fijado a mano; el build pasa pero se pierden los logs                               | Quita la versión explícita. Cuenta como rojo aunque `verify` pase                                                                                            |
| `block()/blockFirst()/blockLast() are blocking, which is not supported in thread ...`      | Llamada bloqueante dentro de la cadena reactiva                                                        | Encadena con `flatMap`/`map` (ver Arquitectura en `CLAUDE.md`)                                                                                               |

Si un secreto aparece en un log de arranque, avisa a la persona sin copiarlo al chat. Lista las advertencias de deprecación en el resumen como deuda técnica.

## 3. Trampas de entorno

- **JDK equivocado (macOS):** `java -version` dice otra versión o Maven reporta otro `JAVA_HOME`. Lista los instalados con `/usr/libexec/java_home -V` y exporta en el mismo comando del build, porque el `export` no persiste entre llamadas del tool Bash: `JAVA_HOME=$(/usr/libexec/java_home -v 21) ./mvnw -B verify`.
- **Maven sin wrapper:** antes de R3 no hay `mvnw`; usa `mvn` y confirma 3.9+ con `mvn -v`. Con wrapper, `Permission denied` se corrige con `chmod +x mvnw` y `git update-index --chmod=+x service/mvnw`; `/usr/bin/env: 'sh\r'` es un `mvnw` con CRLF: vuelve a sacarlo del repo para que `.gitattributes` lo deje en LF.
- **Docker apagado o inaccesible:** `docker info` falla; arranca Docker. Con Colima u otro runtime, Testcontainers puede necesitar `DOCKER_HOST` apuntando a su socket. El hook de push además necesita que Docker comparta la ruta del repo.
- **Puerto 5432 ocupado:** Testcontainers usa puertos aleatorios, así que no choca con el compose; una prueba que se conecta a `localhost:5432` es un defecto de la prueba. El choque real es `docker compose up` con otro PostgreSQL local escuchando: detén ese proceso o pídeselo a la persona.
- **Procesos que cuelgan la sesión:** `spring-boot:run`, `docker compose up` sin `-d` o `tail -f`. Lánzalos en segundo plano o con `-d` y detén solo lo que iniciaste.
- **Caché `~/.m2` corrupta:** `invalid LOC header`, `zip END header not found` o checksums que no cuadran. Borra solo el directorio de ese artefacto en `~/.m2/repository/` y repite. `... was cached in the local repository, resolution will not be reattempted` se destraba con `-U`.
- **Dependencia de `.env`:** el CI no tiene `.env`. Si una prueba solo pasa con `.env` cargado, el defecto está en la prueba o en la configuración.

## 4. Reproducir el CI en local

El job `build-test` de `.github/workflows/ci.yml` corre en `service/` con Temurin 21, caché de Maven y `mvn -B verify` (`./mvnw` desde R3); el job `secretos` corre gitleaks. Lo más cercano en local, con Docker arriba y sin `.env` cargado:

```bash
cd service && JAVA_HOME=$(/usr/libexec/java_home -v 21) ./mvnw -B clean verify
```

Si pasa en local y falla en el CI, revisa en este orden: archivos sin commitear, mayúsculas en rutas (macOS no las distingue, Linux sí) y pruebas que dependen de la hora o la zona horaria (usa el `Clock` inyectable).
