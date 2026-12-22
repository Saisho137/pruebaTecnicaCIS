# CLAUDE.md — Retiros parciales de cesantías (migración de RETCES01)

## Reglas de trabajo

- NUNCA TE DES CRÉDITO EN LOS COMMITS: sin trailer `Co-Authored-By` ni menciones a la IA.
- Sé conciso y ve al grano siempre.
- No seas condescendiente: si la persona se equivoca, díselo.
- Si no estás seguro de algo, dilo claramente en lugar de suponerlo.
- Al escribir markdown, no hagas saltos de línea manuales innecesarios.
- Responde y documenta en español.

## Dominio

Microservicio que reemplaza al programa RPG `RETCES01` del AS400: simula cuánto puede retirar un afiliado de sus cesantías (vivienda `VI` o educación `ED`) y devuelve código de resultado, monto aprobado y fecha de valoración. Todo es ficticio y sintético.

- La spec manda: `spec/spec.md` (reglas RN-01…RN-12, códigos A00/A01/R01–R04/R99, Gherkin, desviaciones D-01/D-02, deuda técnica DT-xx). No implementes una regla que no esté ahí; si falta, actualiza la spec primero.
- Jerarquía de fuentes: decisiones del panel > código del legado + `golden/casos.csv` > `docs/reglas-negocio.md` (ADR-0001).
- Paridad esperada: 191/200 coincidencias exactas + 9 desviaciones registradas. Cualquier otra diferencia es un defecto. Al tocar una regla del legado, usa la skill `paridad-golden`.
- Orden de evaluación: R04 → R01 → R03 → R02; el primero que falla decide.
- Sin festivos fuera de 2025–2027: responde 422 `CALENDARIO_NO_DISPONIBLE`, nunca asumas que no hay festivo.
- Decisiones de diseño: `docs/adr/` (0001 paridad, 0002 estructura, 0003 persistencia y CQRS, 0004 envelope de respuesta, 0005 idempotencia y límites). Una decisión nueva que condicione la arquitectura lleva su ADR.

## Arquitectura

Estructura objetivo (la construye R3; hasta entonces `service/` es el esqueleto inicial con Spring Boot 3.3.5 y MVC): scaffold de Clean Architecture de Bancolombia, sin el plugin, en Maven multi-módulo con Spring Boot 3.5 + WebFlux y Java 21. Paquete base `co.com.proteccion.cis.retiros`.

| Módulo                                               | Contiene                                                                 | Puede depender de   |
| ---------------------------------------------------- | ------------------------------------------------------------------------ | ------------------- |
| `domain/model`                                       | Entidades, value objects, `PoliticaRetiro`, enums, gateways (interfaces) | Solo `reactor-core` |
| `domain/usecase`                                     | Casos de uso de comando y de consulta                                    | `model`             |
| `infrastructure/entry-points/reactive-web`           | `@RestController`, DTOs, Bean Validation, envelope, `WebFilter`          | `model`, `usecase`  |
| `infrastructure/driven-adapters/r2dbc-postgresql`    | Adaptadores de los gateways con `DatabaseClient`                         | `model`             |
| `infrastructure/driven-adapters/calendario-festivos` | Calendario desde CSV del classpath                                       | `model`             |
| `applications/app-service`                           | `main`, configuración, wiring, ArchUnit                                  | Todos               |

Reglas duras:

- El dominio no importa Spring, Jakarta, R2DBC ni nada de `infrastructure`. Lo fuerza el build y lo verifica ArchUnit.
- Ningún adaptador depende de otro adaptador. Los controladores solo hablan con casos de uso.
- La lógica de negocio vive en el dominio: `PoliticaRetiro` es pura y síncrona; los casos de uso orquestan con `Mono`/`Flux`.
- CQRS: comando (`SimularRetiroUseCase` + `SimulacionCommandGateway`, `POST` → 201 + `Location`) separado de consulta (`ConsultarSimulacionUseCase` + `SimulacionQueryGateway`, `GET` → 200 o 404 R99). La consulta nunca escribe; la simulación es inmutable.
- SOLID: una responsabilidad por clase, dependencias hacia abstracciones del dominio, gateways pequeños por lado (ISP).
- Reactivo: nada de `block()`, `subscribe()` manual ni I/O bloqueante en la cadena. Flyway (JDBC) es la única excepción, al arrancar.
- Dinero: `BigDecimal` siempre, con `RoundingMode.DOWN` donde el legado trunca. Nunca `double`, `float` ni `Math.round`. Compara con `compareTo`.
- Fechas: `java.time` con un `Clock` inyectable; nada de `LocalDate.now()` suelto.

## Convenciones de código

- Nombres: lenguaje ubicuo del dominio en español (`Simulacion`, `PoliticaRetiro`, `Motivo`, `CodigoResultado`) con sufijos y términos técnicos en inglés (`UseCase`, `Gateway`, `Controller`, `Adapter`, `Config`, `Test`). Los campos JSON y las rutas siguen la spec.
- `record` para value objects y DTOs; sin Lombok. Inmutabilidad por defecto.
- Respuestas: envelope `{codigo, descripcion, datos, errores}` en éxito y error (ADR-0004, spec §3.2–3.3), centralizado en un `@RestControllerAdvice` más un `WebExceptionHandler` de respaldo. Los códigos R01–R04 son resultados de negocio (201), no errores.
- `POST` idempotente con `Idempotency-Key` opcional (RN-12) y límite de solicitudes en memoria (ADR-0005).
- Pruebas: JUnit 5 + AssertJ, `StepVerifier`, `WebTestClient`, Testcontainers (PostgreSQL 16) y ArchUnit. Cada regla tiene al menos una prueba que nombra su `RN-xx`. Nada de `@Disabled`.
- TDD: prueba en rojo, código mínimo, build verde, commit.

## Seguridad (prohibiciones)

- Cero secretos en el repo: credenciales solo por variables de entorno (`.env`, que no se versiona; ver `.env.example`). Un secreto commiteado se rota, no basta con borrarlo.
- Cero PII ni montos del afiliado en logs. Loguea ids de simulación y códigos de resultado, no saldos, embargos ni identificaciones.
- SQL siempre con parámetros enlazados de `DatabaseClient`. Prohibido concatenar o formatear texto en SQL, incluidos `ORDER BY` y `LIKE`.
- Valida toda entrada en el borde (Bean Validation) con los límites del DDS (spec §3.1).
- Respuestas de error sin stack traces ni mensajes internos. Swagger UI desactivado en el perfil `prod`; Actuator solo `health`.
- No confíes la identidad a un campo del cliente.
- No leas `.env` ni lo muestres en el chat.

## Estándares técnicos

Se activan en el `pom.xml` padre (primer commit de R3) y fallan en `verify`:

- Formato: Spotless con `palantir-java-format`. `spotless:check` en `verify`; en local, `./mvnw spotless:apply`.
- Checkstyle mínimo: sin imports sin usar ni comodín, sin `System.out`/`printStackTrace`, largo de método acotado.
- Cobertura JaCoCo: ≥ 85 % en `domain/*` y ≥ 70 % global, con reporte agregado.
- Maven Enforcer: Java 21, Maven 3.9+ y convergencia de dependencias.
- `.editorconfig` y `.gitattributes` (LF; `golden/` se versiona byte a byte). Markdown con `npx --yes prettier@3 --write <archivo>`.
- Sin SpotBugs, Error Prone ni Sonar (costo de build, falsos positivos y Sonar exigiría un token). El subagente `revisor-calidad` cubre ese hueco en la revisión.

## Comandos

```bash
cp .env.example .env && docker compose up -d   # PostgreSQL 16 local
cd service && ./mvnw -B verify                 # build, pruebas, calidad y paridad (mvn -B verify si no hay wrapper)
cd service && ./mvnw spotless:apply            # formatear
```

Cómo levantar el servicio y abrir Swagger: `service/README.md` (se escribe en R3).

## Git

- Una rama por reto o feature desde `main`: `feature/reto_N-<slug>` (o `feature/<slug>`), con PR a `main` y merge commit. El merge lo hace una persona.
- Commits pequeños con prefijo del reto y conventional commits: `R3: feat(usecase): simulación de retiro con tope por motivo`.
- Cada `git push` y cada PR requieren aprobación explícita en el chat. Nunca push forzado ni `--no-verify`.

## Bitácora AI_LOG.md

Registra en `AI_LOG.md`, en el momento en que ocurre y de forma concisa, lo que pide cada sección: decisiones clave, salidas de la IA que la persona rechazó o corrigió (incluidas las correcciones al plan), correcciones manuales al código con su motivo, y prompts o patrones que funcionaron. Formatea con `npx --yes prettier@3 --write AI_LOG.md` antes de commitear.

## Arnés (`.claude/`)

| Pieza                            | Para qué                                                                                      |
| -------------------------------- | --------------------------------------------------------------------------------------------- |
| `/desarrollar-feature <feature>` | Spec → TDD → revisores → commits; para antes del push y del PR                                |
| `/revisar-pr <número>`           | Revisión de un PR con ambos revisores + criterio propio, comentarios en línea y `reviews/`    |
| Skill `especificar-feature`      | Delta de spec (RN, Gherkin, paridad, ADR) antes de codificar                                  |
| Skill `migracion-rpg-java`       | Inventario del RPG, tipos DDS y equivalencias de semántica RPG → Java                         |
| Skill `paridad-golden`           | Prueba de paridad contra casos dorados, desviaciones y reporte                                |
| Skill `arquitectura-limpia`      | Dónde va cada clase, regla de dependencias, ArchUnit y auditoría                              |
| Skill `cqrs-webflux`             | Comando y consulta reactivos de punta a punta, envelope, idempotencia y errores de Reactor    |
| Skill `pruebas-tdd`              | Ciclo TDD, qué probar por módulo, cobertura del cambio y diagnóstico de fallos                |
| Skill `validacion-build`         | Build en verde antes de cada commit, con autocorrección acotada                               |
| Skill `escribir-skills`          | Principios para crear o editar piezas del arnés (la invoca la persona)                        |
| Agente `revisor-seguridad`       | OWASP Top 10, solo lectura, criterios de rechazo explícitos                                   |
| Agente `revisor-calidad`         | Smells estilo Sonar/ESLint, arquitectura, reactivo y pruebas                                  |
| Hook `guardia-push.sh`           | Bloquea `git push` si gitleaks detecta secretos o si `verify` falla con cambios en `service/` |
