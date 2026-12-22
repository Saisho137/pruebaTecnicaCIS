---
name: especificar-feature
description: Delta de spec antes de codificar. Úsala antes de implementar una feature, al corregir un bug que la spec no cubre o cubre mal, y al aplicar una decisión del panel o una respuesta a una pregunta P-xx; también desde la Fase 1 de /desarrollar-feature.
---

# Delta de spec

`spec/spec.md` es el contrato: el código implementa la spec aprobada. Esta skill produce el **delta**, el texto exacto que se agrega, modifica o deroga en la spec, y lo lleva aprobado a la Puerta 1. El código empieza después de esa aprobación.

## Paso 1. Clasificar el pedido

| Rama                      | Señal                                                       | El delta contiene                                                             |
| ------------------------- | ----------------------------------------------------------- | ----------------------------------------------------------------------------- |
| Feature                   | Comportamiento, campo, endpoint o código de resultado nuevo | RN nuevas, modelo de datos, Gherkin, casos borde                              |
| Bug del servicio          | La spec ya dice lo correcto y el servicio no lo cumple      | Diagnóstico y un escenario o caso borde de regresión que nombra la RN violada |
| Bug de la spec            | La spec contradice al golden, al legado o a una decisión    | Diagnóstico, RN modificada y C-xx; D-xx si cambia la paridad                  |
| Decisión del panel o P-xx | Decisión de negocio con fecha                               | RN modificada, P-xx en "Respondidas por el panel (fecha)", D-xx o DT-xx       |
| Sin comportamiento        | Refactor, build, docs, estándares                           | Nada: dilo en una línea y continúa sin Puerta 1                               |

Terminado cuando: el pedido tiene una rama asignada y, si es un bug, sabes con evidencia si falla el servicio o la spec.

## Paso 2. Triage contra la spec y el código

El pedido es una hipótesis; contrástalo con lo que existe.

1. Lista las secciones de la spec que toca: RN (§4), campos (§3), códigos (§5), contradicciones (§6), desviaciones (§7), casos borde (§8), escenarios (§9), deuda (§10), preguntas (§11), y los ADR de `docs/adr/` que roza.
2. Por cada pieza de `service/` que el pedido implica (regla en `PoliticaRetiro`, caso de uso, gateway, DTO, columna, prueba), marca **existe** (se reutiliza), **parcial** (qué le falta) o **no existe** (se crea), con `archivo:línea`.
3. Marca cada afirmación del pedido como **confirmada**, **discrepa** (de qué fuente), **no verificable** o **bloqueante**. Si la regla viene del RPG, lee `legacy/` con la skill `migracion-rpg-java`.
4. Cuando spec y código difieren, la spec manda y es un bug del servicio; si crees que la spec está mal, llévalo a la persona como pregunta.
5. Pregunta solo lo que cambia el resultado: contrato visible, regla de negocio, fuente de verdad ausente, dependencia o migración nueva. Lo que la spec, el código o una skill ya responden, se responde solo.

Terminado cuando: cada sección de la spec y cada pieza de código implicadas tienen estado y evidencia, y las preguntas pendientes están escritas.

## Paso 3. Redactar las reglas

- **Ids:** una regla nueva toma el siguiente número libre de su serie (RN, C, D, DT, P). Los ids existentes se conservan; una regla retirada queda como `**RN-xx (derogada, <fecha>):** <motivo y reemplazo>`.
- **Forma:** `**RN-xx Nombre (código):** condición → resultado. (fuente)`, una regla por viñeta, con la fórmula explícita y su redondeo (`RoundingMode`) cuando hay cálculo, y como fuente la C-xx, D-xx o decisión del panel con fecha.
- **Orden de evaluación:** una regla que rechaza declara su lugar en la cadena, y la línea "Se evalúan en el orden …" de §4 se reescribe completa.
- **Modelo de datos:** un campo nuevo es una fila de §3.1 o §3.2 con tipo DDS (`—` si no viene del legado), tipo API y validación.
- **Códigos:** un código nuevo es una fila de §5 con significado, HTTP y fuente.
- **Contradicciones:** un choque con el legado, el documento funcional o el golden es una C-xx con quién manda y por qué, según la jerarquía de [ADR-0001](../../../docs/adr/0001-fuente-de-verdad-y-politica-de-paridad.md).
- **Deuda:** un comportamiento incorrecto que se conserva a propósito es una DT-xx con cómo corregirlo y quién lo aprueba.

Terminado cuando: cada RN nueva o modificada tiene id libre, condición sin ambigüedad, fuente y lugar en el orden de evaluación, y cada campo, código, contradicción o deuda nueva tiene su fila.

## Paso 4. Escenarios Gherkin trazables

- Usa el formato del bloque de §9 (`# language: es`). El título cita la regla y su justificación: `Escenario: <qué pasa> (RN-12, C-08)`.
- Un rechazo verifica código, monto 0 y fecha nula (RN-10); un error verifica el HTTP y que no se guarda nada (RN-11).
- Datos sintéticos: montos y fechas inventados, sin identificaciones ni nombres; fechas en 2025–2027 salvo que el escenario pruebe el 422. Si la regla viene del legado, usa un caso del golden y cita su id (`C014`).
- Calcula cada resultado esperado aplicando la regla (a mano o en un script desechable en el scratchpad).
- Arma la tabla de trazabilidad RN → escenario → prueba prevista (clase y `@DisplayName` con el `RN-xx`); la Fase 2 de /desarrollar-feature la cierra.

Terminado cuando: cada RN nueva o modificada tiene al menos un escenario con datos sintéticos y resultado calculado, y una fila en la tabla de trazabilidad.

## Paso 5. Casos borde

Para cada regla recorre: el límite exacto y sus vecinos (`=`, `<`, `>`; día 25 y 26), cero y negativos, la precisión máxima del DDS y uno por encima, fechas que cruzan mes o año, fechas fuera del calendario, y cada regla vecina en el orden de evaluación fallando a la vez (gana la que va primero).

Terminado cuando: cada regla tocada tiene en §8 sus límites y sus choques con las reglas vecinas, cada uno con resultado esperado y la regla que lo decide.

## Paso 6. Impacto en la paridad

1. Decide si el cambio puede alterar algún caso de `golden/casos.csv`: lo altera si la regla viene del legado o mueve la cadena de evaluación.
2. Si puede, carga la skill `paridad-golden`, simula el cambio sobre los 200 casos y anota los ids que cambian.
3. Si cambia el conteo o las diferencias registradas, el delta lleva una D-xx con casos, regla, legado, servicio y aprobación del panel, y actualiza "Paridad esperada" en §7, el escenario de paridad de §9 y la línea de paridad de `CLAUDE.md`. Sin aprobación del panel, la diferencia es un defecto: preséntala como bloqueo.

Terminado cuando: el resumen del delta dice la paridad antes y después medida por simulación, o por qué el cambio no puede afectarla.

## Paso 7. ADR

Escribe un ADR cuando la decisión condiciona la arquitectura o una política: módulo o dependencia nueva, persistencia o esquema no aditivo, contrato público incompatible, jerarquía de fuentes o política de paridad, o una alternativa que alguien podría reabrir. Lo que cabe en una RN o una C-xx se queda en la spec. Para redactarlo, sigue [plantilla-adr.md](plantilla-adr.md).

Terminado cuando: hay un ADR en estado Propuesto, o el resumen del delta dice en una línea por qué no hace falta.

## Paso 8. Preguntas de negocio

Lo que la persona no resuelve en la sesión va a §11 "Abiertas" como `**P-xx** <pregunta>. Default: <qué se implementa mientras tanto>.` El default falla cerrado (como el 422 del calendario) y la RN que lo usa lo cita.

Terminado cuando: ninguna pregunta bloquea y cada pregunta abierta tiene default seguro citado desde su RN.

## Paso 9. Puerta 1

Presenta el delta completo en el chat con el formato de [plantilla-delta.md](plantilla-delta.md); en la rama bug agrega su bloque de diagnóstico. Incluye las referencias cruzadas que cambian (línea de orden de evaluación, §5, §7 y el rango de RN, códigos, desviaciones y paridad de `CLAUDE.md`) y lo que falte de los pasos anteriores como bloqueo. Pide aprobación explícita.

Con la aprobación: aplica el delta a `spec/spec.md` y a las referencias cruzadas, pasa el ADR a Aceptado, formatea con `npx --yes prettier@3 --write <archivos>` y commitea con el prefijo del reto (`R<n>: docs(spec): <qué cambia>`). Si la persona corrigió el delta, regístralo en `AI_LOG.md`.

Terminado cuando: la persona aprobó, la spec y sus referencias cruzadas reflejan el delta en un commit, y la implementación puede empezar.

## Guardarraíles

- Una regla sin RN aprobada no se implementa: vuelve al Paso 3 y llévala a la Puerta 1.
- Un cambio de conteo de paridad sin D-xx aprobada es un defecto: corrígelo o pide la aprobación al panel.
- Un resultado esperado se calcula, nunca se estima: si no puedes calcularlo, márcalo como pregunta.
