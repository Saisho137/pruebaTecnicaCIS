# AI_LOG — bitácora de trabajo con IA

Registra aquí, a medida que avanzas, cómo trabajaste con los agentes. Breve y honesto: se valora más un rechazo bien explicado que una lista larga.

## Decisiones clave

| Reto    | Decisión                                                                                                                                                             | Por qué                                                                                                                           |
| ------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------- |
| R1      | El código y el golden mandan sobre el doc; solo se corrigen los defectos con riesgo (festivos vencidos, embargo mayor que saldo), y cada uno queda documentado       | El golden es la salida real del legado; el doc es de 2016 y está incompleto. Ver ADR-0001                                         |
| R1      | Respuestas del panel: calendario 2025–2027, R03 cuando el embargo supera el saldo (sin `%abs`) y antigüedad por año y mes, que queda como deuda técnica DT-01        | No se fuerza la paridad con los defectos del legado: 191/200 coincidencias más 9 diferencias documentadas (D-01 y D-02)           |
| R1      | Fuera de la cobertura del calendario el servicio responde 422 en lugar de asumir que no hay festivos                                                                 | Asumir que no hay festivos fue justamente el defecto del legado; se prefiere fallar cerrado                                       |
| R1      | Validación estructural (400) separada de los códigos de negocio (R01–R04, que responden 201)                                                                         | Conserva la semántica del legado sin mezclarla con los errores de entrada                                                         |
| R1      | Tres ADR en `docs/adr/`: paridad, estructura y persistencia/CQRS                                                                                                     | Las decisiones que condicionan R3 quedan explícitas antes de construir                                                            |
| General | Una rama `feature/reto_N-*` por reto, con PR a `main` y merge commit. Cada push requiere aprobación explícita                                                        | Se demuestra el flujo por PR y se conserva el historial de commits pequeños, que se evalúa                                        |
| R2      | `@AGENTS.md` se movió a `CLAUDE.local.md` (excluido de git); las reglas personales siguen en `CLAUDE.md`                                                             | El import apuntaba a un archivo no versionado con contexto privado de tooling interno                                             |
| R3      | Estructura del scaffold de Bancolombia clonada sin usar el plugin: WebFlux sobre Maven multi-módulo                                                                  | Los módulos fuerzan en compilación la inversión de dependencias, y el kit exige Maven. Ver ADR-0002                               |
| R3      | Swagger UI/OpenAPI (springdoc webflux) para los cURL, con Postman como respaldo                                                                                      | Documentación ejecutable de la API para la demo                                                                                   |
| R2      | Estándares: Spotless (palantir), Checkstyle mínimo, umbrales de JaCoCo, Enforcer y `.editorconfig`. Se definen en R2 y se activan en el primer commit de R3          | Fallan en `verify` y no solo informan, sin cargar el build. Sonar queda fuera porque exigiría un secreto                          |
| R2      | Nombres: lenguaje ubicuo del dominio en español y términos técnicos en inglés (`SimularRetiroUseCase`, `SimulacionCommandGateway`)                                   | Contradicción entre «el código en inglés» de `CLAUDE.local.md` y los ADR 0002/0003 aprobados; el usuario eligió conservar los ADR |
| R2      | Revisor OWASP y revisor de calidad propios y compactos; la skill de Cloudflare (MIT) solo como referencia de método, sin copiarla, y sin copiar los agentes globales | El README exige un arnés propio, sin configuraciones de terceros                                                                  |
| R2      | `golden/** -text` en `.gitattributes`                                                                                                                                | `golden/casos.csv` viene con CRLF; normalizarlo cambiaría el insumo de la paridad                                                 |
| R2      | El hook de push falla cerrado: sin Docker, o si gitleaks no escaneó los commits, no hay push                                                                         | gitleaks responde «no leaks» con exit 0 aunque no haya podido leer el repo                                                        |
| R4      | La revisión se cierra como Comment en el PR #1 del fork                                                                                                              | GitHub no permite aprobar ni pedir cambios sobre un PR propio                                                                     |

## Salidas de la IA que rechacé

| Reto    | Qué propuso la IA                                                        | Por qué la rechacé                                                                                                          | Cómo lo verifiqué                                            |
| ------- | ------------------------------------------------------------------------ | --------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------ |
| R1      | Versionar el plan en `.claude/plans/`                                    | La regla del repo pone los artefactos de especificación en `spec/`                                                          | README, tabla de entregables                                 |
| R1      | Mantener el esqueleto de un solo módulo con la nomenclatura del scaffold | Quiero la estructura completa del scaffold, con WebFlux                                                                     | Plan v2                                                      |
| R1      | Sección de debate Gradle vs Maven en el plan                             | Ruido: la prueba espera Maven                                                                                               | README: requisitos, "Cómo arrancar" y CI                     |
| R2      | Hook de gitleaks y pruebas en cada `git commit`                          | Hace lento cada commit; se movió a `git push`                                                                               | Plan v3                                                      |
| R2      | Mover las reglas personales de `CLAUDE.md` a `CLAUDE.local.md`           | Son buenas prácticas para el equipo; se revisan en R2                                                                       | Revisión manual de `CLAUDE.md`                               |
| R2      | Un comando específico `/migrar-rpg` y un solo revisor                    | Se pidió un comando genérico para features, otro para revisar PRs (R4) y un segundo revisor de calidad estilo Sonar/ESLint  | Decisión del usuario                                         |
| R2      | Primera versión del hook: confiaba en el exit code de gitleaks           | Dejaba pasar secretos: con el montaje vacío o un ref cacheado por Docker Desktop escaneaba 0 commits y respondía «no leaks» | Matriz de pruebas en un clon desechable con un secreto falso |
| General | Ramas `reto-N/...`                                                       | Convención `feature/reto_N-*`                                                                                               | Decisión del usuario                                         |

## Correcciones manuales al código

| Archivo | Qué cambié a mano | Por qué no lo hizo el agente |
| ------- | ----------------- | ---------------------------- |
|         |                   |                              |

## Prompts o patrones que funcionaron

- Simular el RPG en un script desechable contra `golden/casos.csv` antes de escribir la spec: identificó cada contradicción con los ids de caso (truncamiento, `%abs`, tabla de festivos vencida, antigüedad sin días).
- Revisar el plan en un panel lateral y aplicar correcciones iterativas (v1→v4) antes de ejecutar algo.
- Probar cada hook con una matriz de casos (no push, sin commits, limpio, solo borrados, secreto falso tras reescribir la rama, build roto, build verde) en un clon desechable dentro de una ruta que Docker comparte: encontró dos formas en que gitleaks fallaba abierto.
- Marcar la contradicción de nombres (regla local vs ADR aprobados) y preguntar antes de escribir `CLAUDE.md`, en lugar de elegir en silencio.
