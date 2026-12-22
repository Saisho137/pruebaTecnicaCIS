---
name: migracion-rpg-java
description: Guía para migrar un programa RPG IV (free-format) del AS400 a un microservicio Java 21 / Spring Boot WebFlux con Clean Architecture. Cubre el inventario del programa y su DDS, el mapeo de tipos DDS → Java/SQL/JSON, el mapeo de estructuras RPG (subrutinas, srFin, archivos keyed, CHAIN, ctdata, monitor) a dominio, casos de uso y gateways, las equivalencias de semántica numérica y de fechas, y las trampas típicas del legado. Úsala al leer código de legacy/, al convertir una regla del RPG en dominio Java, o al diseñar el modelo de datos desde un DDS. Para la prueba de paridad y el reporte, usa paridad-golden.
---

# Migración RPG IV → Java (WebFlux + Clean Architecture)

El RPG describe **qué** hace el negocio hoy, con sus defectos. La migración separa tres cosas: la regla (va al dominio), el acceso a archivos (va a gateways y adaptadores) y los parches o datos escondidos en el fuente (van a la spec como contradicciones o a recursos externos). En este repo: `legacy/RETCES01.rpgle`, `legacy/RETCESPF.dds`, spec en `spec/spec.md`.

## Flujo

1. **Inventario** del programa (abajo) → secciones de modelo, reglas y contradicciones de la spec (skill `especificar-feature`).
2. **Simulación** del RPG literal contra el golden en un script desechable, hasta 100 % (skill `paridad-golden`, paso de simulación).
3. **Dominio**: política pura y síncrona con las equivalencias de esta guía (skill `arquitectura-limpia`).
4. **Casos de uso, gateways y adaptadores** a partir de los archivos del RPG (skill `cqrs-webflux`).
5. **Paridad** con la prueba parametrizada y el registro de desviaciones (skill `paridad-golden`).

## Paso 1. Inventario

Lista en la spec, con referencia a la línea del fuente:

1. Interfaz: `dcl-pi` (parámetros de entrada y salida) y cada DDS que el programa abre (`dcl-f`), con su `usage` y su clave (`K`).
2. Constantes (`dcl-c`) y tablas en el fuente (`dcl-s ... ctdata`, `**CTDATA`): son datos de negocio escondidos. Anota qué rango cubren y desde cuándo están vencidas.
3. Flujo: el orden de los `exsr` en el cuerpo principal y cada salida temprana (`exsr srFin`, `return`, `*inlr = *on`). Ese orden es la prioridad de los códigos de resultado.
4. Código muerto: subrutinas sin `exsr` que las invoque, ramas con condiciones imposibles.
5. Parches con comentario de fecha o autor (`// CRV 2016 ...`): suelen esconder un defecto. Cada uno es candidato a contradicción.
6. Efectos: qué escribe (`update`, `write`) y sobre qué registro. En la API eso se vuelve persistencia, no un `update` del registro de entrada.

## Paso 2. Tipos DDS → Java / SQL / JSON

| DDS                      | Significado                                 | Java (dominio)                    | PostgreSQL                 | JSON / validación                                             |
| ------------------------ | ------------------------------------------- | --------------------------------- | -------------------------- | ------------------------------------------------------------- |
| `nA`                     | Texto de longitud fija, relleno con blancos | `String` (o enum si es un código) | `varchar(n)`               | Longitud ≤ n y patrón; recorta blancos al migrar datos        |
| `L` con `DATFMT(*ISO)`   | Fecha                                       | `LocalDate`                       | `date`                     | `yyyy-MM-dd`                                                  |
| `n P d` (empaquetado)    | n dígitos, d decimales                      | `BigDecimal` escala d             | `numeric(n,d)`             | Máximo n−d enteros y d decimales; rechaza más precisión (400) |
| `n S d` (zonado)         | Igual que P, otra representación            | `BigDecimal` escala d             | `numeric(n,d)`             | Igual que P                                                   |
| `n B 0` / `int(10)`      | Entero binario                              | `int` / `long`                    | `integer` / `bigint`       | Rango del tipo                                                |
| `K campo`                | Clave del archivo                           | Identificador del agregado        | `primary key`              | En la API, id generado por el servicio (UUID)                 |
| Campos de salida (`RS*`) | Resultado                                   | `record` de resultado inmutable   | Columnas de la misma tabla | Respuesta                                                     |

Los códigos de 2–3 caracteres con valores cerrados (`VI`, `ED`, `A00`, `R01`) son enums del dominio. Un valor desconocido en la entrada se decide en la spec: error de validación (400) o código de negocio (en RETCES01, motivo desconocido es R01, no 400).

## Paso 3. Estructuras RPG → Java

| RPG                                          | Java en esta arquitectura                                                                                            |
| -------------------------------------------- | -------------------------------------------------------------------------------------------------------------------- |
| Cuerpo principal con `exsr` en secuencia     | Método de la política que aplica las reglas en el mismo orden y devuelve en la primera que decide                    |
| `begsr ... endsr`                            | Método privado de la política, o un value object si calcula un concepto (saldo neto, tope)                           |
| Variables de trabajo globales (`dcl-s w...`) | Valores locales inmutables; nada de estado compartido                                                                |
| `exsr srFin` con código de resultado         | `return` de un `ResultadoSimulacion` (o un tipo sellado aprobado/rechazado)                                          |
| `dcl-f ... usage(*input) keyed` + `chain`    | Gateway de consulta (`...QueryGateway`) que devuelve `Mono.empty()` si no existe                                     |
| `update` / `write` del registro              | Gateway de comando (`...CommandGateway`); la simulación se inserta una vez, inmutable                                |
| `%found` falso                               | `switchIfEmpty` hacia el código de "no existe" (R99 / 404) en el caso de uso o el controlador                        |
| `**CTDATA` / tablas internas                 | Adaptador que lee un recurso versionado (CSV en classpath) detrás de un gateway del dominio, con cobertura explícita |
| `monitor` / `on-error`                       | Excepción de dominio específica, mapeada a `ProblemDetail` en el entry point                                         |
| `*inlr = *on`                                | Sin equivalente: el servicio no tiene estado entre llamadas                                                          |
| `dcl-ds` con overlays                        | `record` con los campos que de verdad se usan; nunca reinterpretes bytes                                             |

## Paso 4. Semántica numérica y de fechas

| RPG IV                                       | Comportamiento                                | Java                                                                           |
| -------------------------------------------- | --------------------------------------------- | ------------------------------------------------------------------------------ |
| Asignar a `packed(n:0)` sin `(h)`            | Trunca los decimales                          | `setScale(0, RoundingMode.DOWN)`                                               |
| `eval(h)` / `%inth` / `%dech`                | Half-adjust: mitad lejos de cero              | `RoundingMode.HALF_UP`                                                         |
| `%int` / `%dec`                              | Trunca                                        | `RoundingMode.DOWN`                                                            |
| Constante `0.90`                             | Decimal exacto                                | `new BigDecimal("0.90")`, nunca desde `double`                                 |
| `%abs(x)`                                    | Valor absoluto                                | Revisa si oculta un negativo que el negocio debía rechazar (en RETCES01, D-02) |
| `%subdt(d : *years/*months)`                 | Solo la parte; restar meses así ignora el día | `(y2 − y1) × 12 + (m2 − m1)`; `Period.between` es otra regla                   |
| `%diff(a : b : *days)`                       | Días entre fechas                             | `ChronoUnit.DAYS.between(b, a)`                                                |
| `%rem(%diff(f : d'2000-01-02' : *days) : 7)` | Día de la semana con domingo = 0              | `f.getDayOfWeek()` (`DayOfWeek`)                                               |
| `%days(n)` sumado a una fecha                | Aritmética de fechas                          | `plusDays(n)`                                                                  |
| Fecha vacía (`*loval`)                       | `0001-01-01`                                  | `null` en la API, documentado como equivalencia de representación              |
| Desbordamiento (MCH1210)                     | El programa se cae                            | Validación de entrada (400) o código de negocio, según la spec                 |

## Trampas del legado

- Campos `A` con blancos a la derecha: compara después de `strip()` solo si el legado lo hace; si no, el blanco es parte del valor.
- División: el resultado toma la precisión del destino; replica la escala intermedia exacta o el último peso cambia.
- Comparaciones de fechas en formatos distintos (`*ISO`, `*DMY`): normaliza a `LocalDate` en el borde.
- Una tabla `ctdata` vencida no falla: devuelve resultados equivocados en silencio. El reemplazo debe fallar cerrado fuera de su cobertura.
- Lógica en el programa que llama (CL, menús) o en triggers del archivo: si el inventario no la ve, la paridad la delata.

## Criterios de rechazo

- Una regla en Java que no se puede señalar en el fuente RPG ni en una decisión registrada.
- Reordenar las validaciones respecto al legado sin una decisión en la spec.
- `double`, `float`, `Math.round` o `new BigDecimal(double)` en montos.
- Replicar un parche defectuoso sin registrarlo como contradicción, o corregirlo sin aprobación.
