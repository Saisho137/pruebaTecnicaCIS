---
name: paridad-golden
description: Procedimiento para demostrar paridad funcional entre un programa legado (RPG IV del AS400) y su reemplazo Java contra casos dorados (golden). Cubre la simulación previa del legado en un script desechable, la prueba de paridad parametrizada, el registro de desviaciones aprobadas y la plantilla de reports/paridad.md. Úsala al migrar o modificar cualquier regla que venga del legado, al escribir o tocar GoldenParityTest, o al generar el reporte de paridad.
---

# Paridad RPG → Java contra casos dorados

Objetivo: que el servicio Java reproduzca la salida del legado caso por caso, y que **cada diferencia sea una decisión registrada, nunca un accidente**. Una diferencia bien explicada vale más que una coincidencia forzada.

En este repo: legado en `legacy/`, golden en `golden/casos.csv`, reglas en `spec/spec.md` (§4), desviaciones aprobadas en `spec/spec.md` (§7) y política en `docs/adr/0001-*`. En otra migración, sustituye esas rutas por las equivalentes.

## Antes de empezar

El inventario del programa RPG y las equivalencias de semántica RPG → Java están en la skill `migracion-rpg-java`. Esta skill arranca cuando ya tienes ese inventario.

## Paso 1. Simular antes de construir

Escribe un script desechable (Python o JShell, fuera del repo o en el scratchpad) que aplique el RPG literal a `golden/casos.csv`. Debe dar 100 % de coincidencia. Si no, el inventario está incompleto: no sigas a Java hasta cerrarlo. Cada contradicción que encuentres entre código, documento y golden va a la matriz de contradicciones de la spec con los ids de caso.

## Paso 2. Prueba de paridad

- Prueba parametrizada que lee el CSV dorado por una ruta que pasa Maven (propiedad de sistema), no por una ruta relativa al directorio de trabajo. Plantilla: [plantilla-prueba-paridad.md](plantilla-prueba-paridad.md).
- El CSV dorado se lee tal cual: este repo lo versiona con CRLF (`golden/** -text`), así que quita el `\r` final de cada línea.
- Cada caso compara código, monto y fecha. Un caso que difiere y **está** en el registro de desviaciones debe diferir exactamente como dice el registro (el valor nuevo esperado). Uno que difiere y **no** está registrado hace fallar la prueba.
- Al final, una aserción global con el conteo esperado (por ejemplo, 191 coincidencias + 9 desviaciones registradas = 200) y la escritura de un resumen en `target/` que sirve de insumo al reporte.
- La prueba ejercita la política de dominio directamente, sin Spring ni base de datos, para que corra en milisegundos.

## Paso 3. Registro de desviaciones

Una desviación se acepta solo si cumple las dos condiciones del ADR de paridad: es un defecto del legado con riesgo de negocio o regulatorio, y tiene aprobación. Cada entrada lleva:

| Campo      | Ejemplo                                        |
| ---------- | ---------------------------------------------- |
| Id         | D-01                                           |
| Casos      | C024, C030, C080, C109, C115                   |
| Regla      | RN-09                                          |
| Legado     | Valora en festivo 2025+ (tabla CTDATA vencida) |
| Servicio   | Siguiente día hábil con calendario 2025–2027   |
| Aprobación | Panel de negocio, 2026-12-22                   |

El registro vive en la spec (fuente única). La prueba lo replica como un mapa `casoId → valores esperados del servicio`; si cambias uno, cambia el otro en el mismo commit.

## Paso 4. Reporte

Genera `reports/paridad.md` con [plantilla-reporte.md](plantilla-reporte.md), a partir del resumen que escribe la prueba. Los números del reporte salen de la ejecución, nunca se escriben a mano.

## Criterios de rechazo

- Una diferencia sin entrada en el registro.
- Una prueba de paridad que se salta casos (`@Disabled`, filtros, `assumeTrue`) o que tolera diferencias con un umbral.
- Ajustar el dominio para que "dé" un caso sin entender la causa en el RPG.
- `double`, `float` o `Math.round` en cálculos de dinero.
