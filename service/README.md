# Servicio de retiros parciales de cesantías

Microservicio que reemplaza al programa RPG `RETCES01`. Simula cuánto puede retirar un afiliado de sus cesantías (vivienda `VI` o educación `ED`) y guarda la simulación para consultarla después. El contrato es [`spec/spec.md`](../spec/spec.md) y las decisiones de diseño están en [`docs/adr/`](../docs/adr).

Stack: Java 21, Spring Boot 3.5 con WebFlux, R2DBC PostgreSQL 16, Flyway y Maven multi-módulo con la estructura del scaffold de Clean Architecture ([ADR-0002](../docs/adr/0002-estructura-scaffold-maven-multimodulo-webflux.md)).

## Requisitos

- JDK 21. Maven no hace falta: el wrapper `./mvnw` descarga Maven 3.9.
- Docker, para PostgreSQL local y para las pruebas con Testcontainers.

## Levantar el servicio

Desde la raíz del repo:

```bash
cp .env.example .env              # define credenciales locales; .env no se versiona
docker compose up -d              # PostgreSQL 16 en localhost:5432
set -a; source .env; set +a       # exporta DB_USER, DB_PASSWORD, DB_URL y DB_R2DBC_URL
cd service && ./mvnw -B -q install -DskipTests && java -jar applications/app-service/target/app-service-0.1.0-SNAPSHOT.jar
```

Flyway crea el esquema al arrancar. El servicio queda en `http://localhost:8080` (`PORT` lo cambia).

| Variable                        | Uso                                     | Valor por defecto                           |
| ------------------------------- | --------------------------------------- | ------------------------------------------- |
| `DB_USER`, `DB_PASSWORD`        | Credenciales de PostgreSQL              | Sin valor: el servicio no arranca sin ellas |
| `DB_URL`                        | JDBC, solo para Flyway                  | `jdbc:postgresql://localhost:5432/retiros`  |
| `DB_R2DBC_URL`                  | R2DBC, en tiempo de ejecución           | `r2dbc:postgresql://localhost:5432/retiros` |
| `LIMITE_SOLICITUDES_POR_MINUTO` | Límite por IP (ADR-0005)                | `120`                                       |
| `SPRING_PROFILES_ACTIVE=prod`   | Apaga Swagger UI, OpenAPI y los webjars | —                                           |

## Swagger y OpenAPI

Fuera del perfil `prod`:

- Swagger UI: <http://localhost:8080/swagger-ui.html>. Cada operación tiene "Try it out" y muestra el cURL.
- Documento OpenAPI: <http://localhost:8080/v3/api-docs>.

## Uso con cURL

Simular (201 con `Location`). `Idempotency-Key` es opcional: con la misma clave y la misma solicitud, un reintento devuelve la misma simulación con `Idempotent-Replayed: true`.

```bash
curl -i -X POST http://localhost:8080/api/v1/retiros-parciales/simulaciones \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: 7b1e4c52-0f3a-4d4e-9a49-2f1d6c8e5a10' \
  -d '{"fechaRadicacion":"2025-11-26","motivo":"ED","fechaAfiliacion":"2018-02-15",
       "saldoDisponible":80326654.62,"valorEmbargos":23497585.40,"valorMatricula":9490000,
       "montoSolicitado":39522000}'
```

Consultar (200, o 404 con `R99`):

```bash
curl -i http://localhost:8080/api/v1/retiros-parciales/simulaciones/<id>
```

Toda respuesta usa el mismo envelope ([ADR-0004](../docs/adr/0004-envelope-de-respuesta-uniforme.md)):

```json
{
  "codigo": "A01",
  "descripcion": "Aprobado por un valor menor",
  "datos": {
    "id": "…",
    "montoAprobado": 9490000,
    "fechaValoracion": "2025-11-27",
    "…": "…"
  },
  "errores": []
}
```

| HTTP | `codigo`                                                     | Cuándo                                                            |
| ---- | ------------------------------------------------------------ | ----------------------------------------------------------------- |
| 201  | `A00`, `A01`, `R01`–`R04`                                    | Simulación creada; los rechazos también son resultados de negocio |
| 200  | Resultado guardado                                           | Consulta                                                          |
| 400  | `SOLICITUD_INVALIDA`                                         | Validación (con `errores`), JSON ilegible o id que no es UUID     |
| 404  | `R99` / `RECURSO_NO_ENCONTRADO`                              | Simulación inexistente / ruta inexistente                         |
| 413  | `SOLICITUD_DEMASIADO_GRANDE`                                 | Cuerpo mayor que 16 KB                                            |
| 406  | `SOLICITUD_INVALIDA`                                         | `Accept` que no admite JSON                                       |
| 415  | `TIPO_NO_SOPORTADO`                                          | `Content-Type` distinto de JSON                                   |
| 422  | `CALENDARIO_NO_DISPONIBLE`, `CLAVE_IDEMPOTENCIA_REUTILIZADA` | Valoración fuera de 2025–2027; clave usada con otra solicitud     |
| 429  | `LIMITE_SOLICITUDES_EXCEDIDO`                                | Límite por IP superado; ver `Retry-After`                         |

Toda respuesta lleva `X-Request-Id` (se reutiliza el del cliente si es válido), `Cache-Control: no-store` y cabeceras de seguridad.

Operación: `/actuator/health` (consulta la base y cuenta para el límite) y las sondas `/actuator/health/liveness` y `/actuator/health/readiness` (fuera del límite). Actuator no expone nada más.

## Build y pruebas

```bash
cd service
./mvnw -B verify          # compila, pruebas, Spotless, Checkstyle, JaCoCo, Enforcer, ArchUnit y paridad
./mvnw spotless:apply     # formatear
```

- La paridad contra los 200 casos dorados corre en `verify` (`GoldenParityTest`) y deja su resumen en `domain/model/target/paridad-resumen.txt`. El reporte está en [`reports/paridad.md`](../reports/paridad.md).
- Cobertura agregada: `applications/app-service/target/site/jacoco-aggregate/index.html`.
- Las pruebas de persistencia y de punta a punta levantan PostgreSQL 16 con Testcontainers. Con Colima, exporta `TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock`.

## Módulos

| Módulo                                               | Contiene                                                                                    |
| ---------------------------------------------------- | ------------------------------------------------------------------------------------------- |
| `domain/model`                                       | `PoliticaRetiro`, `CalendarioFestivos`, `Simulacion`, value objects, excepciones y gateways |
| `domain/usecase`                                     | `SimularRetiroUseCase` (comando) y `ConsultarSimulacionUseCase` (consulta)                  |
| `infrastructure/driven-adapters/r2dbc-postgresql`    | Adaptadores de comando y consulta con `DatabaseClient`                                      |
| `infrastructure/driven-adapters/calendario-festivos` | Calendario desde `docs/festivos-colombia-2025-2027.csv`                                     |
| `infrastructure/entry-points/reactive-web`           | Controladores, DTOs, envelope, manejo de errores y filtros HTTP                             |
| `applications/app-service`                           | `main`, configuración, migraciones Flyway, ArchUnit y pruebas de punta a punta              |
