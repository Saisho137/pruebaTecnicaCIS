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

| Campo DDS  | Tipo DDS  | Campo API         | Tipo API                 | Validación (400 si falla)                                                            |
| ---------- | --------- | ----------------- | ------------------------ | ------------------------------------------------------------------------------------ |
| `SOIDSOL`  | `10A`     | `id` (salida)     | UUID                     | Lo genera el servicio                                                                |
| `SOFECRAD` | `L` (ISO) | `fechaRadicacion` | `LocalDate` `yyyy-MM-dd` | Obligatorio                                                                          |
| `SOMOTIVO` | `2A`      | `motivo`          | texto                    | Obligatorio, patrón `^[A-Z]{2}$`. Un valor que no sea VI ni ED es R01, no 400        |
| `SOFECAFI` | `L` (ISO) | `fechaAfiliacion` | `LocalDate`              | Obligatorio                                                                          |
| `SOSALDO`  | `15P 2`   | `saldoDisponible` | `BigDecimal`             | Obligatorio, ≥ 0, máximo 13 enteros y 2 decimales                                    |
| `SOEMBARG` | `15P 2`   | `valorEmbargos`   | `BigDecimal`             | Obligatorio, ≥ 0, máximo 13 enteros y 2 decimales                                    |
| `SOMATRIC` | `13P 0`   | `valorMatricula`  | `BigDecimal` entero      | Obligatorio, ≥ 0, sin decimales, máximo 13 dígitos                                   |
| `SOMONSOL` | `13P 0`   | `montoSolicitado` | `BigDecimal` entero      | Obligatorio, sin decimales, máximo 13 dígitos. Si es ≤ 0 la respuesta es R04, no 400 |

### 3.2 Salida

| Campo DDS  | Campo API         | Regla                                                         |
| ---------- | ----------------- | ------------------------------------------------------------- |
| `RSCODRES` | `codigoResultado` | Sección 5                                                     |
| —          | `descripcion`     | Texto del código                                              |
| `RSMONAPR` | `montoAprobado`   | Entero en pesos. Es 0 en todos los rechazos                   |
| `RSFECVAL` | `fechaValoracion` | `null` en los rechazos; el legado grababa `0001-01-01` (C-07) |
| —          | `fechaCreacion`   | Instante UTC en que se guardó la simulación                   |

La consulta devuelve la entrada y la salida tal como se guardaron. Las simulaciones son inmutables.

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

Los errores técnicos se devuelven como `ProblemDetail` (RFC 9457): 400 por validación y 422 por calendario no disponible.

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
- Montos con decimales en `montoSolicitado` o `valorMatricula` → 400.
- Montos que superan la precisión del DDS → 400.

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
