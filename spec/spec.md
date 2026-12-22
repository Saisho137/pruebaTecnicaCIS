# Especificación — Simulación de retiro parcial de cesantías (RETCES01)

> Datos y reglas ficticios. Fuentes: `legacy/RETCES01.rpgle`, `legacy/RETCESPF.dds`, `docs/reglas-negocio.md` v1.3, `golden/casos.csv` y `docs/festivos-colombia-2025-2027.csv`. La política de fuentes está en [ADR-0001](../docs/adr/0001-fuente-de-verdad-y-politica-de-paridad.md).

## 1. Alcance

El servicio simula cuánto puede retirar un afiliado de sus cesantías antes de radicar la solicitud formal. Devuelve el código de resultado, el monto aprobado y la fecha de valoración, y guarda la simulación para consultarla después.

- Comando: `POST /api/v1/retiros-parciales/simulaciones`.
- Consulta: `GET /api/v1/retiros-parciales/simulaciones/{id}`.

Queda fuera del alcance radicar la solicitud real, mover dinero e identificar al afiliado (ver P-10).

## 2. Jerarquía de fuentes

1. Las decisiones del panel de negocio del 2026-12-22 están por encima de todo.
2. Después vienen el código del legado y el golden, que coinciden 200/200 entre sí.
3. El documento funcional solo completa la intención; no corrige al código.

Una diferencia con el golden se acepta únicamente si está en la sección 7, con su causa y su aprobación.

## 3. Modelo de datos

### 3.1 Entrada

| Campo DDS  | Tipo DDS  | Campo API                | Tipo API                 | Validación (400 si falla)                                                            |
| ---------- | --------- | ------------------------ | ------------------------ | ------------------------------------------------------------------------------------ |
| `SOIDSOL`  | `10A`     | `id` (salida)            | UUID                     | Lo genera el servicio                                                                |
| `SOFECRAD` | `L` (ISO) | `fechaRadicacion`        | `LocalDate` `yyyy-MM-dd` | Obligatorio, entre `0001-01-01` y `9999-12-31` (rango de `L` *ISO)                   |
| `SOMOTIVO` | `2A`      | `motivo`                 | texto                    | Obligatorio, patrón `^[A-Z]{2}$`. Un valor que no sea VI ni ED es R01, no 400        |
| `SOFECAFI` | `L` (ISO) | `fechaAfiliacion`        | `LocalDate`              | Obligatorio, entre `0001-01-01` y `9999-12-31` (rango de `L` *ISO)                   |
| `SOSALDO`  | `15P 2`   | `saldoDisponible`        | `BigDecimal`             | Obligatorio, ≥ 0, máximo 13 enteros y 2 decimales                                    |
| `SOEMBARG` | `15P 2`   | `valorEmbargos`          | `BigDecimal`             | Obligatorio, ≥ 0, máximo 13 enteros y 2 decimales                                    |
| `SOMATRIC` | `13P 0`   | `valorMatricula`         | `BigDecimal` entero      | Obligatorio, ≥ 0, sin decimales, máximo 13 dígitos                                   |
| `SOMONSOL` | `13P 0`   | `montoSolicitado`        | `BigDecimal` entero      | Obligatorio, sin decimales, máximo 13 dígitos. Si es ≤ 0 la respuesta es R04, no 400 |
| —          | —         | header `Idempotency-Key` | UUID                     | Opcional; si viene, debe ser un UUID (RN-12)                                         |

### 3.2 Salida

| Campo DDS  | Campo API         | Regla                                                         |
| ---------- | ----------------- | ------------------------------------------------------------- |
| `RSCODRES` | `codigoResultado` | Sección 5                                                     |
| —          | `descripcion`     | Texto del código                                              |
| `RSMONAPR` | `montoAprobado`   | Entero en pesos. Es 0 en todos los rechazos                   |
| `RSFECVAL` | `fechaValoracion` | `null` en los rechazos; el legado grababa `0001-01-01` (C-07) |
| —          | `fechaCreacion`   | Instante UTC en que se guardó la simulación                   |

La consulta devuelve la entrada y la salida tal como se guardaron. Las simulaciones son inmutables.

Toda respuesta, exitosa o de error, usa el mismo envelope con `Content-Type: application/json` ([ADR-0004](../docs/adr/0004-envelope-de-respuesta-uniforme.md)):

```json
{
  "codigo": "A01",
  "descripcion": "Aprobado por un valor menor",
  "datos": { "id": "…", "fechaRadicacion": "2025-11-26", "…": "…" },
  "errores": []
}
```

- `codigo`: código de negocio (§5) o técnico (§3.3). `descripcion`: texto para personas, sin datos del afiliado.
- `datos`: `null` en los errores. En `POST` (201) y `GET` (200) lleva `id`, `fechaRadicacion`, `motivo`, `fechaAfiliacion`, `saldoDisponible`, `valorEmbargos`, `valorMatricula`, `montoSolicitado`, `montoAprobado`, `fechaValoracion` y `fechaCreacion`; en ambos casos `codigo` y `descripcion` son el resultado de la simulación (A00–R04).
- `errores`: lista de `{campo, mensaje}` solo en los 400 de validación; `[]` en el resto.
- Los montos salen como número JSON plano (sin notación científica) y `fechaValoracion` se incluye como `null` en los rechazos.
- El `POST` responde con `Location: /api/v1/retiros-parciales/simulaciones/{id}` (relativo).

### 3.3 Errores

Ningún error lleva traza, nombre de clase, SQL ni el valor rechazado. Todos usan el envelope de §3.2, incluidos los que se producen antes de llegar al controlador (filtros, rutas inexistentes).

| Situación                                             | HTTP | `codigo`                         | `descripcion`                                                                |
| ----------------------------------------------------- | ---- | -------------------------------- | ---------------------------------------------------------------------------- |
| Falla de Bean Validation (§3.1)                       | 400  | `SOLICITUD_INVALIDA`             | La solicitud tiene campos inválidos (más `errores`)                          |
| JSON ilegible, fecha mal formada o `id`/clave no UUID | 400  | `SOLICITUD_INVALIDA`             | La solicitud no se puede leer                                                |
| Simulación inexistente (RN-01)                        | 404  | `R99`                            | La simulación no existe                                                      |
| Ruta inexistente                                      | 404  | `RECURSO_NO_ENCONTRADO`          | El recurso no existe                                                         |
| Método no permitido                                   | 405  | `METODO_NO_PERMITIDO`            | El método no está permitido en este recurso                                  |
| `Accept` que no admite JSON                           | 406  | `SOLICITUD_INVALIDA`             | El tipo de respuesta pedido no está disponible                               |
| Cuerpo mayor que 16 KB                                | 413  | `SOLICITUD_DEMASIADO_GRANDE`     | La solicitud supera el tamaño máximo                                         |
| Tipo de contenido no soportado                        | 415  | `TIPO_NO_SOPORTADO`              | El tipo de contenido no está soportado                                       |
| Misma `Idempotency-Key` con otra solicitud (RN-12)    | 422  | `CLAVE_IDEMPOTENCIA_REUTILIZADA` | La clave de idempotencia ya se usó con otra solicitud                        |
| Calendario sin cobertura (RN-09)                      | 422  | `CALENDARIO_NO_DISPONIBLE`       | No hay calendario de festivos para valorar en esa fecha                      |
| Límite de solicitudes excedido                        | 429  | `LIMITE_SOLICITUDES_EXCEDIDO`    | Se superó el límite de solicitudes; reintente después (header `Retry-After`) |
| Error no controlado                                   | 500  | `ERROR_INTERNO`                  | Error interno (la traza va solo al log del servidor)                         |

## 4. Reglas de negocio

Se evalúan en el orden RN-02 → RN-03 → RN-04 → RN-06. La primera regla que falla determina el resultado, igual que en el legado.

- **RN-01 Solicitud inexistente (R99):** consultar un `id` que no existe responde 404 con el código R99. En el legado, R99 salía cuando el `CHAIN` no encontraba la solicitud.
- **RN-02 Monto inválido (R04):** si `montoSolicitado ≤ 0`, la respuesta es R04.
- **RN-03 Motivo válido (R01):** solo se aceptan `VI` (vivienda) y `ED` (educación). Cualquier otro, incluido `CA` (calamidad), es R01.
- **RN-04 Saldo neto (R03):** `neto = saldoDisponible − valorEmbargos`. Si `neto ≤ 0`, la respuesta es R03. **No se aplica el valor absoluto del legado** (decisión del panel, D-02).
- **RN-05 Máximo a retirar:** `maximo = truncar(neto × 0,90)` al peso entero, sin redondeo (C-01).
- **RN-06 Antigüedad para vivienda (R02):** se calcula como `meses = (añoRad − añoAfi) × 12 + (mesRad − mesAfi)`, sin tener en cuenta el día. Si `meses < 12`, la respuesta es R02. El panel decidió conservar este cálculo y registrarlo como deuda técnica (DT-01). Para VI, `tope = maximo`.
- **RN-07 Tope de educación:** `tope = min(maximo, valorMatricula)`. Educación no exige antigüedad.
- **RN-08 Monto aprobado:** `montoAprobado = min(montoSolicitado, tope)`. Es A00 si es igual a lo solicitado y A01 si es menor.
- **RN-09 Fecha de valoración:**
  - Si el día de `fechaRadicacion` es ≤ 25, la valoración es esa misma fecha, aunque no sea hábil.
  - Si es > 25, la valoración es el siguiente día hábil: ni sábado, ni domingo, ni festivo de `docs/festivos-colombia-2025-2027.csv` (decisión del panel, D-01).
  - Si para buscar ese día hábil hace falta consultar una fecha fuera de la cobertura del calendario (2025-01-01 a 2027-12-31), la respuesta es 422 `CALENDARIO_NO_DISPONIBLE`. El servicio no asume que no hay festivos, porque ese fue justamente el defecto del legado.
- **RN-10 Resultado de un rechazo:** con R01, R02, R03 o R04, `montoAprobado = 0` y `fechaValoracion = null`.
- **RN-11 Persistencia:** toda simulación que llega a un código de resultado, sea aprobada o rechazada, se guarda una vez con un UUID y responde 201 con `Location`. Los errores de validación (400) y de calendario (422) no se guardan.
- **RN-12 Idempotencia del comando:** aplica solo a un `POST` con `Idempotency-Key`. Si la clave ya tiene una simulación guardada y la huella de la solicitud coincide, responde 201 con esa misma simulación, el mismo `Location` y el header `Idempotent-Replayed: true`, sin guardar otra ni consultar el calendario. Si la huella difiere, responde 422 `CLAVE_IDEMPOTENCIA_REUTILIZADA`. Una solicitud que terminó en 400 o 422 no guardó nada (RN-11), así que un reintento con la misma clave se procesa como nuevo. La huella es el SHA-256 de la solicitud normalizada (montos sin ceros a la derecha, motivo tal como llega), de modo que un `saldoDisponible` de `1000` y uno de `1000.00` son la misma solicitud. ([ADR-0005](../docs/adr/0005-idempotencia-y-limites-en-memoria.md))

## 5. Códigos de resultado

| Código | Significado                      | HTTP                 | Fuente                         |
| ------ | -------------------------------- | -------------------- | ------------------------------ |
| A00    | Aprobado por el valor solicitado | 201                  | Doc + código                   |
| A01    | Aprobado por un valor menor      | 201                  | Doc + código                   |
| R01    | Motivo no válido                 | 201                  | Doc + código                   |
| R02    | No cumple antigüedad             | 201                  | Doc + código                   |
| R03    | Sin saldo disponible             | 201                  | Doc + código (corregido, D-02) |
| R04    | Monto inválido                   | 201                  | Solo código                    |
| R99    | Simulación no existe             | 404 (en la consulta) | Solo código                    |

Los errores técnicos usan el envelope de §3.2 con los códigos de §3.3. El `descripcion` de un resultado de negocio es el texto de la columna "Significado".

## 6. Contradicciones entre fuentes

| Id   | Tema                     | Código del legado                  | Documento funcional              | Golden                             | Manda                                               | Por qué                                                                           |
| ---- | ------------------------ | ---------------------------------- | -------------------------------- | ---------------------------------- | --------------------------------------------------- | --------------------------------------------------------------------------------- |
| C-01 | Redondeo del máximo      | Trunca (`packed(13:0)` sin `(h)`)  | "Redondear al peso"              | Trunca (21 casos lo evidencian)    | Código                                              | El golden es la salida real y es consistente al 100 %; el doc es de 2016          |
| C-02 | Embargo mayor que saldo  | `%abs`: aprueba (parche CRV 2016)  | R03, "el neto nunca es negativo" | Aprueba (4 casos)                  | Doc, confirmado por el panel                        | El parche escondía una caída (MCH1210) y aprobaba retiros sobre saldos embargados |
| C-03 | Festivos                 | Tabla interna 2023–2024            | "Siguiente día hábil"            | Valora en festivos 2025+ (5 casos) | Doc + calendario 2025–2027, confirmado por el panel | La tabla del legado está vencida desde 2025                                       |
| C-04 | Antigüedad para vivienda | Meses calendario, sin días         | "Mínimo un año"                  | 364 días pasan (5 casos)           | Código, confirmado por el panel                     | Decisión de negocio; se registra como DT-01                                       |
| C-05 | R04 y R99                | Existen                            | No los menciona                  | R04 en 3 casos                     | Código                                              | El doc está incompleto                                                            |
| C-06 | Calamidad (CA)           | R01; `srCalamidad` nunca se invoca | "En evaluación"                  | R01 (3 casos)                      | Código                                              | El comentario de 2017 dice "pendiente concepto de jurídica, no activar"           |
| C-07 | Fecha en los rechazos    | `0001-01-01`                       | No lo define                     | Vacía                              | Golden (`null`)                                     | Diferencia de representación, no de negocio                                       |

## 7. Desviaciones de paridad aprobadas

Paridad esperada: **191/200 coincidencias exactas y 9 diferencias explicadas**. Cualquier otra diferencia hace fallar la prueba.

- **D-01 Festivos 2025+ (5 casos)**:
  - C024: 2026-05-01 → 2026-05-04.
  - C030: 2026-06-29 → 2026-06-30.
  - C080: 2026-11-02 → 2026-11-03.
  - C109: 2025-06-30 → 2025-07-01.
  - C115: 2026-06-29 → 2026-06-30.
  - Solo cambia la fecha; el código y el monto coinciden.
- **D-02 Embargo mayor que saldo (4 casos)**: C034, C061, C170 y C188 esperan A00 en el golden. El servicio devuelve R03, monto 0 y fecha `null`.

## 8. Casos borde

- `saldo = embargos` → R03 (neto = 0). No hay ningún caso en el golden; se cubre con una prueba unitaria.
- `embargos > saldo` → R03 (D-02).
- `montoSolicitado = 0` o negativo → R04, aunque el motivo también sea inválido: R04 se evalúa primero (C065, C105).
- Motivo inválido con saldo neto en cero → R01, porque RN-03 se evalúa antes que RN-04.
- Vivienda con neto en cero y poca antigüedad → R03, porque RN-04 se evalúa antes que RN-06.
- Antigüedad: 12 meses calendario con menos de 365 días → aprueba (C014, DT-01). 11 meses → R02.
- `fechaAfiliacion` posterior a `fechaRadicacion` en vivienda → meses negativos → R02.
- Educación con `valorMatricula = 0` → A01 por $0, igual que el legado. No hay caso en el golden (P-06, DT-04).
- Radicación el día 25 → valora ese mismo día. Día 26 → siguiente día hábil.
- Radicación con día ≤ 25 en sábado, domingo o festivo → valora ese mismo día (C003, P-07).
- El siguiente día hábil puede caer en el mes o el año siguientes (por ejemplo, 2025-12-31).
- La búsqueda de día hábil sale de la cobertura del calendario → 422 (RN-09).
- Montos con decimales en `montoSolicitado` o `valorMatricula` → 400, aunque sean ceros (`1300000.00`).
- Fecha fuera de `0001-01-01`…`9999-12-31` (por ejemplo `+10000-01-01`) → 400; sin esta cota terminaba en 500 al guardar el rechazo.
- Montos que superan la precisión del DDS → 400.
- `GET` con un `id` que no es UUID → 400 `SOLICITUD_INVALIDA`, no R99 (§3.3).
- Radicación con día ≤ 25 fuera de 2025–2027 → valora ese mismo día sin consultar el calendario: no hay 422 (RN-09).
- Un rechazo R01–R04 no consulta el calendario: un rechazo radicado el 2027-12-31 responde 201, no 422 (RN-09, RN-10).
- Misma `Idempotency-Key` y mismo cuerpo enviados en paralelo → una sola fila; el segundo recibe la simulación del primero (RN-12).
- Misma clave con `saldoDisponible` `1000` y luego `1000.00` → repetición, no 422 (RN-12).
- Reintento con la misma clave después de un 422 de calendario → se procesa como nuevo (RN-11, RN-12).

## 9. Criterios de aceptación

```gherkin
# language: es
Característica: Simular retiro parcial de cesantías

  Antecedentes:
    Dado el calendario de festivos de Colombia 2025-2027

  Escenario: Aprobación total por vivienda (RN-08)
    Dada una solicitud radicada el "2025-02-08" con motivo "VI", afiliación "2006-11-12", saldo 22212395.12, embargos 8591500.05 y monto solicitado 1300000
    Cuando se simula el retiro
    Entonces el código de resultado es "A00"
    Y el monto aprobado es 1300000
    Y la fecha de valoración es "2025-02-08"

  Escenario: El máximo se trunca, no se redondea (RN-05, C-01)
    Dada una solicitud radicada el "2025-09-24" con motivo "VI", afiliación "2009-03-28", saldo 150847591.79, embargos 41071678.71 y monto solicitado 107668404
    Cuando se simula el retiro
    Entonces el código de resultado es "A01"
    Y el monto aprobado es 98798321

  Escenario: Educación topada por la matrícula y valorada el siguiente día hábil (RN-07, RN-09)
    Dada una solicitud radicada el "2025-11-26" con motivo "ED", saldo 80326654.62, embargos 23497585.40, matrícula 9490000 y monto solicitado 39522000
    Cuando se simula el retiro
    Entonces el código de resultado es "A01"
    Y el monto aprobado es 9490000
    Y la fecha de valoración es "2025-11-27"

  Escenario: El siguiente día hábil salta un festivo de 2025+ (RN-09, D-01)
    Dada una solicitud radicada el "2026-04-30" con motivo "ED", saldo 123024534.00, embargos 0, matrícula 7755000 y monto solicitado 121672641
    Cuando se simula el retiro
    Entonces la fecha de valoración es "2026-05-04"

  Esquema del escenario: Monto solicitado inválido (RN-02)
    Dada una solicitud válida con monto solicitado <monto>
    Cuando se simula el retiro
    Entonces el código de resultado es "R04"
    Y el monto aprobado es 0
    Y la fecha de valoración es nula
    Ejemplos:
      | monto  |
      | 0      |
      | -50000 |

  Esquema del escenario: Motivo no válido (RN-03)
    Dada una solicitud válida con motivo "<motivo>"
    Cuando se simula el retiro
    Entonces el código de resultado es "R01"
    Ejemplos:
      | motivo |
      | CA     |
      | XX     |

  Esquema del escenario: Sin saldo neto disponible (RN-04, D-02)
    Dada una solicitud de vivienda válida con saldo <saldo> y embargos <embargos>
    Cuando se simula el retiro
    Entonces el código de resultado es "R03"
    Y el monto aprobado es 0
    Ejemplos:
      | saldo        | embargos     |
      | 1000000.00   | 1000000.00   |
      | 129823063.35 | 214520042.24 |

  Escenario: Vivienda sin antigüedad mínima (RN-06)
    Dada una solicitud radicada el "2025-10-02" con motivo "VI", afiliación "2025-05-09", saldo 98767226.79, embargos 0 y monto solicitado 98007304
    Cuando se simula el retiro
    Entonces el código de resultado es "R02"

  Escenario: La antigüedad se cuenta en meses calendario sin días (RN-06, DT-01)
    Dada una solicitud radicada el "2026-10-17" con motivo "VI", afiliación "2025-10-18", saldo 103032869.42, embargos 0 y monto solicitado 5466000
    Cuando se simula el retiro
    Entonces el código de resultado es "A00"

  Escenario: Consultar una simulación guardada (RN-11)
    Dada una simulación creada con el comando
    Cuando se consulta por el id devuelto en "Location"
    Entonces la respuesta es 200 con la misma entrada y el mismo resultado

  Escenario: Consultar una simulación inexistente (RN-01)
    Cuando se consulta un id que no existe
    Entonces la respuesta es 404 con el código "R99"

  Escenario: Entrada inválida
    Dada una solicitud sin "fechaRadicacion"
    Cuando se simula el retiro
    Entonces la respuesta es 400 con el detalle del campo
    Y no se guarda ninguna simulación

  Escenario: Calendario sin cobertura (RN-09)
    Dada una solicitud aprobable radicada el "2027-12-31"
    Cuando se simula el retiro
    Entonces la respuesta es 422 "CALENDARIO_NO_DISPONIBLE"

  Escenario: Paridad con el legado
    Dados los 200 casos de "golden/casos.csv"
    Cuando se simulan todos
    Entonces 191 coinciden exactamente
    Y las 9 diferencias son exactamente las registradas en D-01 y D-02

  Escenario: Consultar con un id mal formado (§3.3)
    Cuando se consulta el id "no-es-uuid"
    Entonces la respuesta es 400 con el código "SOLICITUD_INVALIDA"

  Escenario: Un rechazo no consulta el calendario (RN-09, RN-10)
    Dada una solicitud radicada el "2027-12-31" con motivo "CA"
    Cuando se simula el retiro
    Entonces el código de resultado es "R01"
    Y la fecha de valoración es nula

  Escenario: Reintento idempotente (RN-12)
    Dada una simulación creada con la Idempotency-Key "7b1e4c52-0f3a-4d4e-9a49-2f1d6c8e5a10"
    Cuando se repite el mismo POST con esa clave
    Entonces la respuesta es 201 con el mismo id y "Idempotent-Replayed: true"
    Y hay una sola simulación guardada

  Escenario: Clave reutilizada con otra solicitud (RN-12)
    Dada una simulación creada con la Idempotency-Key "7b1e4c52-0f3a-4d4e-9a49-2f1d6c8e5a10"
    Cuando se envía otra solicitud con esa clave
    Entonces la respuesta es 422 con el código "CLAVE_IDEMPOTENCIA_REUTILIZADA"

  Escenario: Límite de solicitudes (§3.3)
    Dado un cliente que superó el límite por minuto
    Cuando envía otra solicitud
    Entonces la respuesta es 429 con el código "LIMITE_SOLICITUDES_EXCEDIDO" y el header "Retry-After"
```

## 10. Deuda técnica

- **DT-01 Antigüedad sin días:** se conservan los meses calendario por decisión del panel. Hoy 364 días cuentan como un año (C014, C018, C078, C132, C134). Para corregirlo hay que medir la antigüedad con `Period` a la fecha exacta y aprobarlo con negocio.
- **DT-02 Calendario de festivos:** solo cubre 2025–2027 y no tiene dueño definido (P-01b). Después de 2027 el servicio responde 422 en lugar de equivocarse sin avisar.
- **DT-03 Calamidad doméstica:** `srCalamidad` (tope del 50 %) no se migra mientras no exista concepto jurídico.
- **DT-04 Educación con matrícula en 0:** se aprueba A01 por $0, igual que el legado, hasta que negocio responda P-06.

## 11. Preguntas de negocio

### Respondidas por el panel (2026-12-22)

- **P-01 Festivos:** se usa el calendario 2025–2027 y no se fuerza la paridad. Las diferencias se documentan en D-01.
- **P-02 Embargo mayor que saldo:** la respuesta es R03 y no se replica el `%abs`. Las diferencias se documentan en D-02.
- **P-03 Antigüedad:** se cuentan solo año y mes, y queda como DT-01.

### Abiertas (con el default adoptado)

- **P-01b** ¿Quién mantiene el calendario de festivos después de 2027? Default: 422 fuera de cobertura.
- **P-04** ¿Se confirma el truncamiento frente al redondeo del documento? Default: truncar (C-01).
- **P-05** ¿Calamidad (CA) sigue inactiva? Default: R01.
- **P-06** ¿Educación con matrícula en 0 debe rechazarse? ¿Educación exige antigüedad? Default: el comportamiento del legado (DT-04) y sin exigir antigüedad.
- **P-07** ¿Es válido valorar en un día no hábil cuando se radica el día 25 o antes? Default: sí, como el legado y el doc.
- **P-08** ¿La fecha de radicación la envía el cliente o la pone el servidor (America/Bogota)? ¿Se aceptan fechas pasadas o futuras? Default: la envía el cliente y no se restringe.
- **P-09** ¿Un saldo o embargo negativo, o un monto con decimales, es R04 u otro error? Default: 400 de validación.
- **P-10** ¿La simulación debe identificar al afiliado y por cuánto tiempo se retiene? Default: no se guarda PII y la retención no está definida.
