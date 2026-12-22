---
description: Desarrolla una feature de punta a punta en este repo: especificación → generación con TDD → revisión de seguridad y calidad → commits. Se detiene a pedir confirmación antes del push y del PR.
argument-hint: "<descripción de la feature o referencia a la regla RN-xx> [rama base, por defecto main]"
---

# /desarrollar-feature

Feature: `$ARGUMENTS`

Sigue las fases en orden, con las reglas de `CLAUDE.md` en todas. Las **únicas paradas** son las dos puertas marcadas; todo lo demás se ejecuta e informa. Responde y documenta en español; el código, según la convención de nombres de `CLAUDE.md`.

## Fase 0. Preparar

1. `git status` limpio; si no, detente y muéstralo.
2. Rama desde la base actualizada (`git fetch` y `git switch -c feature/<reto_N-slug | slug> origin/main`). El prefijo de commit sale del reto en curso (`R1:`–`R4:`); si la feature es posterior a la prueba, usa conventional commits sin prefijo.
3. Lee lo que aplique: `spec/spec.md` (reglas RN, Gherkin, desviaciones), `docs/adr/`, y el código de los módulos que vas a tocar.

## Fase 1. Especificar

1. Ubica la feature en la spec. Si cambia o agrega comportamiento, redacta el delta: regla RN nueva o modificada, escenario Gherkin, casos borde, y si contradice al legado, la entrada en la matriz de contradicciones.
2. Si la decisión condiciona la arquitectura (módulo nuevo, dependencia nueva, cambio de persistencia o de contrato), redacta un ADR corto en `docs/adr/`.
3. Si toca una regla que viene del legado RPG o la prueba de paridad, carga la skill **`paridad-golden`** y sigue su procedimiento.

> **Puerta 1.** Muestra el delta de spec (y el ADR, si hay) completo en el chat y espera aprobación explícita. Si la feature no cambia comportamiento (refactor, build, docs), dilo y pasa sin parar.

Commit: `RN: docs(spec): ...`.

## Fase 2. Generar con TDD

Por cada regla o escenario aprobado, en porciones pequeñas:

1. Prueba en rojo que nombre la regla (`RN-xx`) en el nombre o en `@DisplayName`.
2. Código mínimo para ponerla en verde, en la capa correcta (dominio puro → caso de uso → adaptador → entry point).
3. `cd service && ./mvnw -B verify` (o `mvn -B verify` si aún no hay wrapper). Si falla Spotless, `./mvnw spotless:apply` y vuelve a verificar. No avances con el build en rojo.
4. Commit de la porción: `RN: feat(<módulo>): ...` o `test(...)`. Un commit por porción coherente.

Si la feature afecta reglas del legado, la prueba de paridad debe seguir en verde con el mismo conteo; un cambio de conteo exige actualizar el registro de desviaciones y volver a la Puerta 1.

## Fase 3. Revisar

1. Lanza en paralelo, en un solo mensaje, los subagentes **`revisor-seguridad`** y **`revisor-calidad`** con el alcance `git diff origin/main...HEAD`.
2. Corrige todo lo bloqueante que reporten y los hallazgos Mayores/Altos razonables. Lo que decidas no corregir va con su motivo al resumen final.
3. Si hubo correcciones, vuelve a correr el build y relanza solo el revisor que bloqueó. Máximo dos vueltas; si sigue bloqueando, detente y explícalo.

## Fase 4. Registrar

Actualiza `AI_LOG.md` con lo que pide cada sección (decisiones, salidas rechazadas o corregidas, correcciones manuales, patrones que funcionaron), formatea con `npx --yes prettier@3 --write AI_LOG.md` y commitea (`RN: docs(ai-log): ...`).

## Fase 5. Entregar

> **Puerta 2.** Muestra en el chat:
>
> - la lista de commits (`git log --oneline origin/main..HEAD`);
> - el resultado del build y los veredictos de ambos revisores, con lo que quedó sin corregir y por qué;
> - el título y la descripción del PR que vas a abrir.
>
> Pregunta explícitamente si haces push de la rama y abres el PR. No hagas push sin un "sí".

Con la aprobación:

1. `git push -u origin <rama>`. El hook `PreToolUse` corre gitleaks y, si la rama toca `service/`, el build; si bloquea, muestra el motivo, corrige y vuelve a la Puerta 2.
2. `gh pr create --base main` con la descripción aprobada.
3. Informa la URL del PR. El merge lo hace una persona.
