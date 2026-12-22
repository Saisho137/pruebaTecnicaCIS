---
name: paridad-golden
description: Procedimiento para migrar un programa RPG IV del AS400 a Java con paridad funcional demostrada contra casos dorados (golden). Cubre la ingeniería inversa del RPG, la tabla de equivalencias de semántica RPG → Java (packed, half-adjust, %abs, fechas, CTDATA), la simulación previa en un script desechable, la prueba de paridad parametrizada, el registro de desviaciones aprobadas y la plantilla de reports/paridad.md. Úsala al migrar o modificar cualquier regla que venga del legado, al escribir o tocar GoldenParityTest, o al generar el reporte de paridad.
---

# Paridad RPG → Java contra casos dorados

Objetivo: que el servicio Java reproduzca la salida del legado caso por caso, y que **cada diferencia sea una decisión registrada, nunca un accidente**. Una diferencia bien explicada vale más que una coincidencia forzada.

En este repo: legado en `legacy/`, golden en `golden/casos.csv`, reglas en `spec/spec.md` (§4), desviaciones aprobadas en `spec/spec.md` (§7) y política en `docs/adr/0001-*`. En otra migración, sustituye esas rutas por las equivalentes.

## Paso 1. Inventario del programa RPG

Antes de escribir Java, lista en la spec:

1. Entradas y salidas: el `dcl-pi` y el DDS del archivo físico (tipo, longitud y decimales de cada campo).
2. Constantes (`dcl-c`) y tablas en el fuente (`ctdata`, `dim`, `perrcd`): son datos de negocio escondidos en el código. Anota qué rango cubren.
3. Orden de evaluación: la secuencia de `exsr` y el primer `srFin` que corta el flujo define la prioridad de los códigos de resultado.
4. Código muerto: subrutinas sin `exsr` que las invoque.
5. Parches con comentario de fecha o autor: suelen esconder defectos (en RETCES01, el `%abs` de 2016).

## Paso 2. Equivalencias de semántica RPG → Java

| RPG IV                                            | Comportamiento                                       | Java                                                                                        |
| ------------------------------------------------- | ---------------------------------------------------- | ------------------------------------------------------------------------------------------- |
| `packed(13:0)` destino de una expresión sin `(h)` | Trunca los decimales                                 | `setScale(0, RoundingMode.DOWN)`                                                            |
| `eval(h)`                                         | Half-adjust: redondea a la mitad hacia arriba        | `RoundingMode.HALF_UP`                                                                      |
| `packed(15:2)`                                    | 13 enteros y 2 decimales exactos                     | `BigDecimal` con escala 2; valida precisión en la entrada. Nunca `double`                   |
| `%abs(x)`                                         | Valor absoluto                                       | Revisa si oculta un caso negativo que el negocio debía rechazar                             |
| `%subdt(d : *years/*months)`                      | Extrae solo la parte; restar meses así ignora el día | `(y2 - y1) * 12 + (m2 - m1)` para paridad; `Period.between` es otra regla                   |
| `%diff(a : b : *days)`                            | Días entre fechas                                    | `ChronoUnit.DAYS.between(b, a)`                                                             |
| `%rem(%diff(f : d'2000-01-02' : *days) : 7)`      | Día de la semana con domingo = 0                     | `DayOfWeek` de `java.time`                                                                  |
| `chain` sin `%found`                              | Registro inexistente                                 | Código de "no existe" (R99) o 404                                                           |
| `date` sin valor (`*loval`)                       | `0001-01-01`                                         | `null` en la API, documentado como equivalencia de representación                           |
| Tabla `ctdata`                                    | Datos fijos en el fuente                             | Recurso externo versionado (CSV) con cobertura explícita; fuera de cobertura, falla cerrado |
| Desbordamiento numérico (MCH1210)                 | El programa se cae                                   | Validación de entrada (400) o código de negocio, según la spec                              |

## Paso 3. Simular antes de construir

Escribe un script desechable (Python o JShell, fuera del repo o en el scratchpad) que aplique el RPG literal a `golden/casos.csv`. Debe dar 100 % de coincidencia. Si no, el inventario está incompleto: no sigas a Java hasta cerrarlo. Cada contradicción que encuentres entre código, documento y golden va a la matriz de contradicciones de la spec con los ids de caso.

## Paso 4. Prueba de paridad

- Prueba parametrizada que lee el CSV dorado por una ruta que pasa Maven (propiedad de sistema), no por una ruta relativa al directorio de trabajo. Plantilla: [plantilla-prueba-paridad.md](plantilla-prueba-paridad.md).
- El CSV dorado se lee tal cual: este repo lo versiona con CRLF (`golden/** -text`), así que quita el `\r` final de cada línea.
- Cada caso compara código, monto y fecha. Un caso que difiere y **está** en el registro de desviaciones debe diferir exactamente como dice el registro (el valor nuevo esperado). Uno que difiere y **no** está registrado hace fallar la prueba.
- Al final, una aserción global con el conteo esperado (por ejemplo, 191 coincidencias + 9 desviaciones registradas = 200) y la escritura de un resumen en `target/` que sirve de insumo al reporte.
- La prueba ejercita la política de dominio directamente, sin Spring ni base de datos, para que corra en milisegundos.

## Paso 5. Registro de desviaciones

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

## Paso 6. Reporte

Genera `reports/paridad.md` con [plantilla-reporte.md](plantilla-reporte.md), a partir del resumen que escribe la prueba. Los números del reporte salen de la ejecución, nunca se escriben a mano.

## Criterios de rechazo

- Una diferencia sin entrada en el registro.
- Una prueba de paridad que se salta casos (`@Disabled`, filtros, `assumeTrue`) o que tolera diferencias con un umbral.
- Ajustar el dominio para que "dé" un caso sin entender la causa en el RPG.
- `double`, `float` o `Math.round` en cálculos de dinero.
