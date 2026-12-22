# Plan v4: Prueba técnica CIS, de RETCES01 a microservicio Spring WebFlux

## Hallazgos verificados

- Simulé el RPG contra el golden. Coincide 200/200 si se trunca, no se redondea, y no se usan festivos de 2025 en adelante, porque la tabla CTDATA llega solo a 2024. La única diferencia es de forma: en los rechazos el legado devuelve `0001-01-01` y el golden deja el campo vacío.
- Contradicciones:
  - Redondeo: el doc dice redondear y el código trunca (unos 21 casos).
  - Embargo mayor que saldo: `%abs` aprueba y el doc pide R03 (C034, C061, C170, C188).
  - Festivos vencidos (C024, C030, C080, C109, C115).
  - Antigüedad: cuenta meses sin mirar días (C014, C018, C078, C132, C134).
- R04 y R99 no aparecen en el doc. CA se rechaza con R01 porque `srCalamidad` es código muerto. Con día ≤ 25 se valora aunque caiga en fin de semana o festivo (C003). Ningún caso golden cubre R03.
- `gh` ya apunta al fork (`Saisho137/pruebaTecnicaCIS`). El PR #1 del fork lo abriste tú, y GitHub no deja aprobar ni pedir cambios sobre un PR propio. Por eso la revisión se cierra como **Comment**, con la decisión explícita en el texto y en `reviews/pr-auditoria.md`.

## Flujo Git

- Una rama por reto (`feature/reto_1-spec`, `feature/reto_2-arnes`, `feature/reto_3-servicio`, `feature/reto_4-revision-pr`), cada una con su PR a `main` en el fork. Merge commit con CI en verde.
- Mensajes con este formato: `R3: feat(usecase): simulación de retiro con tope por motivo`. Sin trailer de coautoría.
- **Cada `git push` lleva tu aprobación explícita**. `.claude/settings.json` deja `git push` en modo `ask`, y el hook de R2 valida antes de cada push.
- `/export` de cada sesión a `sessions/rN-*.md`, revisada por si trae datos personales.

## R0 Arranque

- `.env` y `docker compose up -d`. Ya está hecho: `@AGENTS.md` vive en `CLAUDE.local.md`, que está excluido de git, y tus reglas personales siguen en `CLAUDE.md` para revisarlas en R2.
- Te muestro este plan, lo apruebas y lo versiono como `R1: docs(plan)` en `spec/plan-solucion.md`.

## R1 Especificar → `spec/spec.md` + ADRs

- Ingeniería inversa con un subagente, contrastada con el doc y con mi script golden.
- Contenido de la spec:
  - reglas RN numeradas, en el orden R04 → R01 → R03 → R02;
  - modelo de datos DDS → dominio → API;
  - códigos de resultado;
  - casos borde;
  - Gherkin por regla;
  - matriz de contradicciones que indica qué fuente manda y por qué;
  - preguntas de negocio.
- Las 3 preguntas al panel se hacen al inicio de R1, para tener las respuestas antes de R3.
- `docs/adr/`:
  - ADR-001: fuente de verdad y política de paridad.
  - ADR-002: estructura del scaffold de Bancolombia sobre Maven multi-módulo con WebFlux.
  - ADR-003: persistencia reactiva y CQRS (R2DBC + Flyway por JDBC).

## R2 Arnés → `CLAUDE.md` + `.claude/`

- `CLAUDE.md`: tus reglas personales, si caben, más el dominio, las reglas de capas del scaffold, CQRS, SOLID, BigDecimal, cero secretos y cero PII en logs, SQL parametrizado, comandos Maven y convención de commits.
- Skills en `.claude/skills/`: `paridad-golden` (prueba, desviaciones y reporte), `migracion-rpg-java`, `especificar-feature`, `arquitectura-limpia`, `cqrs-webflux`, `pruebas-tdd`, `validacion-build` y `escribir-skills` (guía para escribir skills). Los comandos las cargan por fase.
- Lista blanca de dominios de documentación en `.claude/settings.json`.
- Subagentes de solo lectura con criterios de rechazo explícitos: `agents/revisor-seguridad.md` (OWASP Top 10, método inspirado en `cloudflare/security-audit-skill`) y `agents/revisor-calidad.md` (smells estilo Sonar/ESLint, arquitectura, reactivo y pruebas).
- Comandos genéricos: `commands/desarrollar-feature.md` (spec → TDD → revisores → commits; para antes del push y del PR) y `commands/revisar-pr.md` (ambos revisores + criterio propio, comentarios en línea y `reviews/`; sirve para R4).
- Hook `PreToolUse` sobre `git push`, no sobre cada commit, para que los commits sigan siendo rápidos. Bloquea el push si gitleaks (vía docker, versión fijada) detecta secretos en los commits que se van a subir, si no pudo escanearlos, o si `verify` falla cuando la rama tocó `service/`. Se suma al `ask` de push.
- `.gitignore`: agregar `CLAUDE.local.md` y `.claude/settings.local.json` para que el equipo no versione su configuración local por error.
- Estándares técnicos, que quedan definidos en `CLAUDE.md`:
  - Spotless con `palantir-java-format`: `spotless:check` en `verify` y `spotless:apply` en local.
  - Checkstyle con reglas mínimas: sin imports sin usar ni wildcard, sin `System.out`, largo de método acotado.
  - Umbrales de JaCoCo: ≥ 85 % en `domain/*` y ≥ 70 % global, verificados en `verify`.
  - Maven Enforcer: Java 21, Maven 3.9+ y convergencia de dependencias.
  - `.editorconfig` y `.gitattributes`; prettier para markdown.
  - Sin SpotBugs, Error Prone ni Sonar: por costo de build, falsos positivos y porque Sonar exigiría un token.

## R3 Construir → `service/` con la estructura del scaffold, sin usar el plugin

- Maven multi-módulo, como espera el kit: el comando `cd service && mvn -B verify` y el CI quedan iguales. Se reemplaza el esqueleto de un solo módulo por la estructura del scaffold reactivo:
  - `applications/app-service`
  - `domain/model`
  - `domain/usecase`
  - `infrastructure/entry-points/reactive-web`
  - `infrastructure/driven-adapters/r2dbc-postgresql`
  - `infrastructure/driven-adapters/calendario-festivos`
- Inversión de dependencias forzada por el build, con un `pom.xml` padre y módulos: `model` no depende de ningún módulo y solo usa `reactor-core` (cero Spring); `usecase` depende solo de `model`; los adaptadores dependen de `model`; `app-service` ensambla todo. Si `domain` importa algo de afuera, no compila.
- Refuerzo con ArchUnit en `app-service`: nada de `org.springframework..` en `domain`, y ningún adaptador depende de otro adaptador. Sustituye al `validateStructure` del plugin.
- Stack: Spring Boot 3.5.x con Java 21 y Maven Wrapper. Al arrancar verifico cuál es la última 3.x vigente.
- Primer commit de R3: el `pom.xml` padre con los módulos y los plugins de calidad, antes de cualquier código de negocio.
- CQRS:
  - Lado comando: `SimularRetiroUseCase` + `SimulacionCommandGateway`.
  - Lado consulta: `ConsultarSimulacionUseCase` + `SimulacionQueryGateway`.
  - Un controlador por lado: `POST` responde 201 con `Location`; `GET` responde 200, o 404 con R99.
- Dominio: `PoliticaRetiro` pura y síncrona, `BigDecimal` con `RoundingMode.DOWN`, `Motivo` y `CodigoResultado`.
- Entrada: Bean Validation y respuestas con envelope uniforme (ADR-0004); idempotencia y límites en memoria (ADR-0005).
- Persistencia con R2DBC Postgres. Flyway corre las migraciones por JDBC. Los festivos se leen de un CSV del classpath.
- Swagger UI con `springdoc-openapi-starter-webflux-ui` 2.x. Uso `@RestController` reactivos y no routers funcionales, para que la UI se documente sola y exponga los cURL. Se apaga en el perfil prod. Si sale mal, recurro a una colección de Postman.
- Pruebas:
  - unitarias por regla, incluido R03;
  - `StepVerifier` y `WebTestClient`;
  - Testcontainers con Postgres;
  - ArchUnit;
  - `GoldenParityTest` sobre los 200 casos, leyendo `golden/casos.csv` por una ruta que pasa Maven. Falla ante cualquier diferencia no registrada y produce el insumo de `reports/paridad.md`.
- CI: sigue `mvn -B verify`. Solo se ajusta la ruta del artefacto de JaCoCo, con un reporte agregado. gitleaks no se toca. `service/README.md` explica cómo ejecutar y Swagger, sin tocar el README del reto.

## R4 Revisar el PR → `reviews/pr-auditoria.md`

- Paso primero el subagente y después mi propio criterio. Comento en línea con `gh api`: hallazgo, severidad y corrección.
- Hallazgos:
  - password en `application-dev.yml` (hay que rotarla);
  - SQL injection en `motivo` y en `ORDER BY`;
  - PII en logs;
  - `double` para dinero;
  - test deshabilitado;
  - una query que escribe;
  - handler acoplado a infraestructura;
  - `usuario` sin autenticar;
  - incompatibilidad con la nueva estructura.
- Decisión: pedir cambios, registrada como una revisión Comment sobre el PR #1 del fork, por la limitación de GitHub. En el reporte separo lo que encontró el agente, lo que encontré yo y lo que descarté.

## Cierre (minuto 210)

- Todo mergeado a `main`, `AI_LOG.md` lleno y sesiones exportadas.

## Preguntas de negocio sin respuesta en la información actual

1. (Top) Festivos: ¿se usa el calendario 2025–2027 o se replica el legado, que valora en festivo? ¿Quién mantiene el calendario después de 2027?
2. (Top) Embargo mayor que saldo: ¿se responde R03, como dice el doc, o se aprueba como hace hoy `%abs`?
3. (Top) Antigüedad para vivienda: ¿se cuentan meses calendario sin mirar días, o un año exacto?
4. Redondeo: ¿se confirma el truncamiento del legado o se pasa al redondeo del doc?
5. Calamidad (CA): ¿sigue en R01 o se activa con tope del 50 %?
6. Educación: ¿una matrícula de 0 se rechaza en lugar de aprobar A01 por $0? ¿Educación exige antigüedad?
7. Si se radica en un día no hábil con día ≤ 25, ¿se valora ese mismo día?
8. Fecha de radicación: ¿la envía el cliente o es la del servidor (America/Bogota)? ¿Se aceptan fechas futuras o pasadas?
9. Saldo o embargo negativos, o montos con decimales: ¿R04, otro código o error de validación?
10. ¿Hay que identificar al afiliado y por cuánto tiempo se retiene la simulación? Sería PII y el DDS no la contempla.
