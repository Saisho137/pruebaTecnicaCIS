---
description: Revisa un pull request de GitHub con los subagentes revisor-seguridad y revisor-calidad más criterio propio, deja comentarios en línea (hallazgo, severidad y corrección), cierra con una revisión de GitHub y documenta la decisión en reviews/. Se detiene antes de publicar nada en el PR.
argument-hint: "<número de PR>"
---

# /revisar-pr

PR: `$ARGUMENTS`

Responde y documenta en español. Las **únicas paradas** son las dos puertas marcadas.

## Fase 1. Contexto

1. `gh pr view $ARGUMENTS --json number,title,author,body,baseRefName,headRefName,headRefOid,files,url`.
2. `gh pr diff $ARGUMENTS` para el diff completo, y `git fetch origin pull/$ARGUMENTS/head:pr-$ARGUMENTS` para leer los archivos completos con `git show pr-$ARGUMENTS:<ruta>`. No hagas checkout: tu working tree no se toca.
3. Lee `CLAUDE.md`, `spec/spec.md` y los ADR que el cambio afecte. Anota si el PR está escrito sobre una estructura que ya no existe en `main`.

## Fase 2. Revisión de los agentes

Lanza en paralelo, en un solo mensaje, **`revisor-seguridad`** y **`revisor-calidad`** con el alcance "PR #$ARGUMENTS" (`gh pr diff $ARGUMENTS`). Guarda sus tablas tal como llegan: son la sección "Qué encontró el agente".

## Fase 3. Criterio propio

1. Verifica cada hallazgo de los agentes contra el código: confirma, ajusta la severidad o descártalo con el motivo.
2. Busca lo que los agentes no cubren: cumplimiento de la spec y del contrato de la API, CQRS, compatibilidad con la estructura de módulos actual (rama "Auditar" de la skill **`arquitectura-limpia`**), pruebas que faltan (**`pruebas-tdd`**), migraciones de base de datos, impacto en la paridad (**`paridad-golden`**).
3. Decide: **aprobar**, **pedir cambios** o **rechazar**, con una justificación de dos o tres líneas.

## Fase 4. Borrador

1. Prepara un comentario en línea por hallazgo confirmado, sobre la línea del lado nuevo del diff (`side: RIGHT`), con este formato:

   ```text
   **[Severidad] Hallazgo** — <qué está mal y por qué importa>
   **Corrección propuesta:** <cambio concreto, con código si aplica>
   ```

2. Redacta `reviews/pr-<slug>.md` con:
   - PR, autor, fecha y decisión.
   - Justificación de la decisión.
   - Hallazgos confirmados (tabla: severidad, archivo:línea, hallazgo, corrección, origen: agente / propio).
   - Qué encontró el agente, qué encontré yo y qué descarté de lo que dijo el agente (con el motivo).

> **Puerta 1.** Muestra en el chat los comentarios en línea, el cuerpo de la revisión y el evento (`APPROVE`, `REQUEST_CHANGES` o `COMMENT`). Espera aprobación explícita antes de publicar. GitHub no permite `APPROVE` ni `REQUEST_CHANGES` sobre un PR propio: en ese caso el evento es `COMMENT` y la decisión va explícita en el cuerpo.

## Fase 5. Publicar y versionar

1. Publica una sola revisión con todos los comentarios:

   ```bash
   gh api repos/{owner}/{repo}/pulls/$ARGUMENTS/reviews --method POST --input review.json
   ```

   `review.json` (en el scratchpad, no en el repo) lleva `commit_id` (el `headRefOid`), `event`, `body` y `comments: [{path, line, side: "RIGHT", body}]`. Si GitHub rechaza una línea (fuera del diff), muévela al cuerpo de la revisión con su `archivo:línea`.

2. Verifica con `gh api repos/{owner}/{repo}/pulls/$ARGUMENTS/reviews` que la revisión quedó publicada y agrega su URL al reporte.
3. Commit del reporte y de `AI_LOG.md` con el prefijo del reto (`R4: docs(review): ...`).

> **Puerta 2.** Pide confirmación explícita antes del push de la rama del reporte y de abrir su PR, igual que en `/desarrollar-feature`.

4. Borra la rama local `pr-$ARGUMENTS`.
