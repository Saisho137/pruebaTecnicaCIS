# Revisión del PR #1 — "Agrega auditoría de simulaciones"

| Campo    | Valor                                                                                                                                          |
| -------- | ---------------------------------------------------------------------------------------------------------------------------------------------- |
| PR       | [Saisho137/pruebaTecnicaCIS#1](https://github.com/Saisho137/pruebaTecnicaCIS/pull/1), rama `feature/auditoria-simulaciones`                    |
| Commit   | `f821967` (autor del commit: Andrés Ruiz, dev externo; PR abierto desde mi fork)                                                               |
| Revisor  | Santiago Betancur Duque, con los subagentes `revisor-seguridad` y `revisor-calidad`                                                            |
| Fecha    | 2026-12-22                                                                                                                                     |
| Decisión | **Rechazar** (cerrar el PR y rehacerlo). Se publica como `COMMENT` porque GitHub no permite aprobar ni rechazar un PR propio.                  |
| Revisión | [pullrequestreview-6463300554](https://github.com/Saisho137/pruebaTecnicaCIS/pull/1#pullrequestreview-6463300554), con 17 comentarios en línea |

## Justificación

El PR tiene tres hallazgos críticos: inyección SQL por `motivo`, inyección SQL por `ORDER BY` y una credencial de base de datos en un repo público. Además, expone y loguea PII en endpoints anónimos, maneja el dinero en `double` y deshabilita la prueba que lo detecta. La auditoría no está en la spec y guarda PII en contra de ADR-0003 §5 y de la P-10. Funcionalmente no cumple su objetivo: nada inserta simulaciones en la tabla, así que el "reporte diario" suma 0 sobre todo el histórico.

No es un caso de "pedir cambios" por tres razones. Corregirlo es reescribir los 7 archivos. Está escrito sobre el esqueleto MVC + `JdbcTemplate`, que ADR-0002 y ADR-0003 reemplazan en R3. Y mergear el commit `f821967` mete el secreto en el historial de `main`. Lo correcto es rotar la credencial, llevar la necesidad al panel (P-10), hacer el delta de spec y ADR, y abrir un PR nuevo sobre la estructura de R3.

## Hallazgos confirmados

Rutas: `J/` = `service/src/main/java/co/com/proteccion/cis/retiros/`, `R/` = `service/src/main/resources/`, `T/` = `service/src/test/java/co/com/proteccion/cis/retiros/`.

| #   | Severidad | Archivo:línea                                                  | Hallazgo                                                                                                                                           | Corrección                                                                                            | Origen                 |
| --- | --------- | -------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------- | ---------------------- |
| H1  | Crítica   | `J/infrastructure/persistence/AuditoriaJdbcRepository.java:33` | Inyección SQL: `motivo` se concatena en el `WHERE` (A03, CWE-89); llega desde `POST /consultas` y desde `GET /total/{motivo}`                      | Parámetro enlazado `?`, columnas explícitas, `@Pattern(VI\|ED)` en el borde                           | Ambos agentes          |
| H2  | Crítica   | `J/infrastructure/persistence/AuditoriaJdbcRepository.java:35` | Inyección SQL: `orden` libre en el `ORDER BY`                                                                                                      | Lista blanca en el servidor; 400 si la clave no existe                                                | Ambos agentes          |
| H3  | Crítica   | `R/application-dev.yml:6`                                      | Contraseña del ambiente compartido en claro, en un repo público (A02, CWE-798)                                                                     | Rotarla, usar `${DB_*}` y no mergear el commit                                                        | Ambos agentes          |
| H4  | Alta      | `J/infrastructure/web/AuditoriaController.java:27`             | Endpoints anónimos (no hay Spring Security) que devuelven `numeroDocumento` y montos (A01, CWE-306)                                                | No exponer el endpoint hasta definir la autenticación; responder con un DTO sin PII y paginado        | Seguridad              |
| H5  | Alta      | `J/infrastructure/web/AuditoriaController.java:28`             | Se loguea el request completo, con PII; posible log forging (CWE-532/117)                                                                          | Loguear solo el motivo validado y la cantidad de resultados                                           | Ambos agentes          |
| H6  | Alta      | `J/application/query/ConsultarAuditoriaHandler.java:26`        | La identidad (`usuario`) se toma del body y se guarda en la columna `numero_documento`; `"CONSULTA"` como código de resultado; `now()` sin `Clock` | Identidad del principal, columna propia, enum `EventoAuditoria`, `Clock` inyectado                    | Ambos agentes + propio |
| H7  | Alta      | `J/application/query/ConsultarAuditoriaHandler.java:25`        | La consulta escribe (rompe CQRS) y se expone como `POST`; la escritura no tiene transacción                                                        | Separar el comando del rastro; la consulta va por `GET` y solo lee                                    | Ambos agentes          |
| H8  | Alta      | `J/application/query/ConsultarAuditoriaHandler.java:4`         | La aplicación importa el repositorio JDBC concreto y usa Spring; no hay puerto                                                                     | Gateways de comando y de consulta en el dominio                                                       | Calidad                |
| H9  | Alta      | `J/application/query/ConsultarAuditoriaHandler.java:34`        | El "reporte diario" no filtra por fecha, y nada inserta simulaciones: el total sale 0 y suma las filas de las propias consultas                    | Definir el evento en la spec y hacer `SUM` en SQL con un rango de fechas y parámetros                 | **Propio**             |
| H10 | Alta      | `J/domain/model/AuditoriaSimulacion.java:14`                   | Dinero en `double` (también en `:23`, `Handler:34`, `Controller:33`, `Repository:42` y la migración)                                               | `BigDecimal` de punta a punta, `NUMERIC(15,2)`                                                        | Ambos agentes          |
| H11 | Alta      | `T/application/query/ConsultarAuditoriaHandlerTest.java:15`    | `@Disabled` sobre la prueba que demuestra H10                                                                                                      | Quitarlo, migrar a `BigDecimal` y usar `isEqualByComparingTo`                                         | Ambos agentes          |
| H12 | Alta      | `R/db/migration/V2__auditoria_simulacion.sql:4`                | Guarda PII (`numero_documento`) en contra de ADR-0003 §5 y de la P-10, sin decisión del panel                                                      | Quitar la columna hasta que se responda la P-10; si se aprueba, ADR con retención y control de acceso | **Propio**             |
| H13 | Media     | `R/db/migration/V2__auditoria_simulacion.sql:7`                | `DOUBLE PRECISION`, sin `NOT NULL` (NPE en el mapper), `TIMESTAMP` sin zona y sin índice                                                           | `NUMERIC`, `TIMESTAMPTZ`, `NOT NULL`, `CHECK` sobre el motivo, índice `(motivo, fecha_evento)`        | Calidad + propio       |
| H14 | Media     | `J/infrastructure/web/AuditoriaController.java:23`             | Sin Bean Validation; `numeroDocumentoAfiliado` no se usa                                                                                           | `@Valid` + `@Pattern`, `@Validated` en el path; quitar los campos sobrantes                           | Ambos agentes          |
| H15 | Media     | `J/infrastructure/persistence/AuditoriaJdbcRepository.java:37` | Resultado sin límite ni paginación (CWE-770)                                                                                                       | `LIMIT ? OFFSET ?` con un tope en el servidor                                                         | Seguridad              |
| H16 | Media     | `T/application/query/ConsultarAuditoriaHandlerTest.java:22`    | No hay pruebas del handler, del repositorio, del controlador ni de la validación; el nombre de la clase no corresponde a lo que prueba             | Pruebas unitarias con dobles, Testcontainers (incluido un caso de inyección) y `WebTestClient`        | Calidad                |
| H17 | Baja      | `J/infrastructure/web/AuditoriaController.java:7`              | Import con comodín                                                                                                                                 | Imports explícitos                                                                                    | **Propio**             |

Hallazgos que van solo en el cuerpo de la revisión, porque no tienen una línea del diff donde anclarlos:

- **Sin spec ni ADR:** la funcionalidad no aparece en `spec/spec.md`, y `CLAUDE.md` exige el delta de spec antes del código. (Calidad)
- **Estructura obsoleta:** el código está escrito sobre el esqueleto MVC + `JdbcTemplate`, que ADR-0002 y ADR-0003 reemplazan por WebFlux + R2DBC multi-módulo. Los paquetes `application/query` e `infrastructure/web` no existen en la estructura objetivo. (Propio; el agente de calidad lo mencionó entre los descartados)
- **Commit:** el commit no tiene el prefijo del reto ni sigue conventional commits. (Propio)
- **Paridad:** el PR no la afecta, porque no toca `PoliticaRetiro`, la simulación ni el golden. (Propio)

## Qué encontró el agente

**`revisor-seguridad`** (veredicto: pedir cambios; criterios de rechazo 1 a 7):

- Críticas: S1 (inyección SQL por `motivo`), S2 (inyección SQL por `ORDER BY`) y S3 (credencial en el repo).
- Altas: S4 (endpoints anónimos que exponen PII), S5 (identidad tomada del body), S6 (PII en logs y log forging), S7 (`double` para dinero) y S8 (`@Disabled`).
- Medias: S9 (sin Bean Validation) y S10 (sin paginación).
- Baja: S11 (la consulta escribe y usa `now()` sin `Clock`).
- Dejó por validar: permisos de `retiros_app` y consultas apiladas, el alcance de red del host de dev, `include-message`/`include-stacktrace` y si el perfil `dev` usa datos reales.

**`revisor-calidad`** (veredicto: pedir cambios; reglas AR1, AR3, CO1 y PR2):

- Bloqueantes: Q1 (la aplicación depende de infraestructura), Q2 (la consulta escribe), Q3 a Q5 (`double` en el modelo, la API, el repositorio y la columna) y Q6 (`@Disabled`).
- Mayores: Q7 (faltan pruebas), Q8 (`now()` sin `Clock`) y Q15 (sin spec).
- Menores: Q9 (literales mágicos y `"CONSULTA"` como código de resultado), Q10 (`String` en lugar de enums), Q11 (`* 1.0`), Q12 (campo sin uso), Q13 (sin `NOT NULL`, NPE, `SELECT *`) y Q14 (javadoc engañoso y `@Transactional` mal puesto).

## Qué encontré yo

- **H9.** El reporte no cumple su objetivo: no filtra por día, y ningún código inserta eventos de simulación, así que el total es siempre 0 y además cuenta las filas de las propias consultas. El argumento de rendimiento para usar `double` no se sostiene: el costo está en traer todas las filas a memoria, no en sumarlas.
- **H12.** La tabla introduce PII en contra de una decisión vigente (ADR-0003 §5) y de una pregunta abierta al panel (P-10). Ningún agente lo cruzó con los ADR.
- **H13 (parte).** `TIMESTAMP` sin zona, falta un índice para el filtro por motivo y falta un `CHECK` sobre el motivo.
- **H17.** Import con comodín, que el Checkstyle del repo prohíbe.
- **Decisión.** Rechazar en lugar de pedir cambios: el código no sobrevive a R3 (ADR-0002 y ADR-0003) y el commit contiene el secreto.
- **Paridad.** No se afecta.
- **Commit.** No sigue la convención del repo.

## Qué descarté o ajusté de lo que dijeron los agentes

| Origen                  | Afirmación                                                                                     | Qué hice                     | Motivo                                                                                                                                                                                                     |
| ----------------------- | ---------------------------------------------------------------------------------------------- | ---------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Seguridad S3            | "Hay que reescribir o descartar la rama" para quitar el secreto                                | Ajustado                     | Reescribir la rama no saca el secreto de GitHub ni del upstream (`dcorrealhub/pruebaTecnicaCIS` tiene el mismo commit). Lo que lo neutraliza es la rotación. El rechazo evita que el commit entre a `main` |
| Seguridad S11           | La consulta que escribe es "Baja"                                                              | Subida a Alta (H7)           | Rompe una regla dura de `CLAUDE.md` y de ADR-0003 (la consulta nunca escribe), no solo la trazabilidad                                                                                                     |
| Seguridad S1            | Posible DDL/DML por consultas apiladas                                                         | Queda por validar            | No lo confirmé contra la versión del driver ni contra los permisos de `retiros_app`. La severidad crítica no depende de eso: la lectura por `UNION` ya basta                                               |
| Calidad Q3–Q5 / Seg. S7 | Cinco hallazgos separados por el mismo `double`                                                | Consolidados en H10 y H13    | Es una sola causa; un comentario por capa sería ruido en el PR                                                                                                                                             |
| Calidad Q10             | Tipar con los enums `Motivo` y `CodigoResultado`                                               | Menor, dentro de H10         | Esos enums todavía no existen en `main` (se crean en R3); la recomendación aplica cuando el PR se rehaga                                                                                                   |
| Calidad Q11, Q14        | `* 1.0` muerto; javadoc engañoso                                                               | Dentro de H10 y H9           | Son correctos pero menores; no justifican comentarios aparte                                                                                                                                               |
| Calidad (descartados)   | "La rama está detrás de `main` y podría reintroducir borrados de `.claude/`, `spec/` y `docs/` | Ajustado a una nota          | Con el diff de tres puntos (lo que GitHub mergea) solo entran los 7 archivos; un merge no borra lo que la rama nunca tocó. Basta con mencionarlo                                                           |
| Calidad RX1–RX3         | Sin violaciones reactivas                                                                      | De acuerdo, pero lo reubiqué | No hay cadena reactiva, pero eso mismo es el problema: `JdbcTemplate` contradice ADR-0003 y el código no sobrevive a R3. Por eso pesa en la decisión de rechazar                                           |
