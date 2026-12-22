# Plantilla: delta de spec para la Puerta 1

Muéstralo completo en el chat. Cada bloque lleva el texto tal como quedará en `spec/spec.md`, no una descripción del cambio. Omite las secciones que el pedido no toca y di "sin cambios" en el resumen.

````markdown
## Delta de spec — <título corto>

- **Tipo:** feature | bug del servicio | bug de la spec | cambio del panel (<fecha>) | P-xx respondida
- **Pedido:** <una o dos líneas con lo que se pidió>
- **Reglas afectadas:** RN-xx (nueva), RN-yy (modificada), RN-zz (derogada)
- **Orden de evaluación:** <antes> → <después> | sin cambios
- **Paridad:** 191/200 + 9 registradas → <n>/200 + <m> registradas | sin cambios (motivo)
- **ADR:** ADR-000N <título> (Propuesto) | no aplica (motivo)

### Triage

| Afirmación o pieza      | Estado                                              | Evidencia                        |
| ----------------------- | --------------------------------------------------- | -------------------------------- |
| <regla, campo o clase>  | confirmada / discrepa / no verificable / bloqueante | `<archivo:línea>` o § de la spec |
| <artefacto en service/> | existe / parcial (qué falta) / no existe            | `<archivo:línea>`                |

### §3 Modelo de datos

| Campo DDS | Tipo DDS | Campo API | Tipo API | Validación (400 si falla) |
| --------- | -------- | --------- | -------- | ------------------------- |

### §4 Reglas de negocio

Se evalúan en el orden <cadena completa actualizada>.

- **RN-xx Nombre (código):** <condición> → <resultado>. (<fuente o decisión>)

### §5 Códigos · §6 Contradicciones · §7 Desviaciones · §10 Deuda

<filas o viñetas nuevas con el mismo formato de la sección>

### §8 Casos borde

- <entrada límite> → <resultado> (RN-xx).

### §9 Criterios de aceptación

```gherkin
  Escenario: <qué pasa> (RN-xx)
    Dada <precondición con datos sintéticos>
    Cuando se simula el retiro
    Entonces el código de resultado es "<código>"
```

### Trazabilidad

| Regla | Escenario | Prueba prevista                             |
| ----- | --------- | ------------------------------------------- |
| RN-xx | <título>  | `<ClasePrueba>` · `@DisplayName("RN-xx …")` |

### §11 Preguntas de negocio

- **P-xx** <pregunta>. Default: <qué se implementa mientras tanto>.

### Referencias cruzadas a actualizar

- `CLAUDE.md`: <rango de RN, códigos, desviaciones o paridad> | ninguna

¿Apruebas el delta para aplicarlo a la spec y empezar la implementación?
````

## Si es un bug

Agrega, antes del triage:

```markdown
### Diagnóstico

- **Comportamiento actual:** <qué hace hoy, con la entrada que lo reproduce y la evidencia>
- **Comportamiento esperado:** <qué dice la spec (RN-xx) o qué debería decir>
- **Causa raíz (hipótesis):** <componente y motivo; "a confirmar" si no está verificada>
- **Riesgo de regresión:** bajo / medio / alto — <qué otros flujos pasan por ahí>
- **Prueba de regresión:** <escenario o caso borde que falla hoy y pasa con la corrección>
```

Si el servicio incumple la spec, el delta se reduce al diagnóstico, el escenario o caso borde de regresión y la trazabilidad: las RN no cambian.
