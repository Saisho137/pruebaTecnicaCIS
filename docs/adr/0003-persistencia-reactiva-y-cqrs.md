# ADR-0003: Persistencia reactiva y CQRS

- Estado: Aceptado
- Fecha: 2026-12-22

## Contexto

El servicio expone dos operaciones:

- Un comando, `POST /api/v1/retiros-parciales/simulaciones`, que simula y guarda.
- Una consulta, `GET /api/v1/retiros-parciales/simulaciones/{id}`, que lee.

El README pide separarlas según CQRS. WebFlux exige acceso no bloqueante a datos (ADR-0002). El kit trae PostgreSQL 16 (`docker-compose.yml`), Flyway y credenciales por variables de entorno.

## Decisión

1. El acceso en tiempo de ejecución usa R2DBC PostgreSQL con `DatabaseClient` y SQL explícito con parámetros enlazados. Nunca se concatena texto en el SQL.
2. Flyway sigue migrando el esquema por JDBC al arrancar (`spring.flyway.url`, `user` y `password` desde variables de entorno). Es lo único que usa JDBC.
3. CQRS:
   - Escritura: `SimulacionCommandGateway` + adaptador de escritura, usados por `SimularRetiroUseCase`.
   - Lectura: `SimulacionQueryGateway` + adaptador de lectura, usados por `ConsultarSimulacionUseCase`.
   - Ambos lados comparten una sola tabla, `simulacion`.
   - La simulación es inmutable: se inserta una vez y no se actualiza.
4. El `id` (UUID) lo genera el caso de uso, no la base, para que el comando responda `201` con `Location` sin releer.
5. Se guardan la entrada y el resultado de la simulación. No se guarda PII, porque el DDS no identifica al afiliado.
6. Las pruebas del adaptador y de integración usan Testcontainers con PostgreSQL 16; las unitarias, dobles de los gateways.

## Alternativas descartadas

- JDBC bloqueante envuelto en `boundedElastic`: bloquea hilos y contradice el modelo reactivo.
- Un modelo de lectura separado con eventos: es sobreingeniería para un agregado inmutable con lectura por id. Los gateways separados permiten evolucionar hacia eso sin tocar el dominio.
- H2 en memoria para las pruebas: tiene diferencias de dialecto con PostgreSQL, y Docker está disponible tanto en local como en `ubuntu-latest`.

## Consecuencias

- Conviven dos drivers: `r2dbc-postgresql` para la aplicación y `postgresql` JDBC para Flyway.
- El CI necesita Docker para Testcontainers; `ubuntu-latest` lo trae.
- El `POST` no es idempotente: cada llamada crea una simulación nueva. Es aceptable porque una simulación no tiene efectos financieros. Actualizado por [ADR-0005](0005-idempotencia-y-limites-en-memoria.md): con `Idempotency-Key` el `POST` es idempotente.
