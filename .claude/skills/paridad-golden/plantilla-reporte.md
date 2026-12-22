# Plantilla: reports/paridad.md

Copia la estructura y llena cada valor con la salida de la ejecución (`target/paridad-resumen.txt` y el reporte de Surefire). No escribas números a mano.

```markdown
# Reporte de paridad — <PROGRAMA> → <servicio>

- Fecha de ejecución: <aaaa-mm-dd>
- Commit: <sha corto>
- Comando: `cd service && ./mvnw -B verify`
- Prueba: `<ruta de GoldenParityTest>`
- Casos: <N> de `golden/casos.csv`

## Resultado

| Métrica                               | Valor                                                        |
| ------------------------------------- | ------------------------------------------------------------ |
| Coincidencias exactas                 | <n> / <N>                                                    |
| Desviaciones registradas y observadas | <m>                                                          |
| Diferencias no registradas            | 0 (si no es 0, la prueba falla y este reporte no se publica) |

## Desviaciones aprobadas

| Id   | Casos | Regla | Legado | Servicio | Causa | Aprobación |
| ---- | ----- | ----- | ------ | -------- | ----- | ---------- |
| D-01 | ...   | RN-.. | ...    | ...      | ...   | ...        |

## Equivalencias de representación (no son desviaciones)

- <ej.: fecha `0001-01-01` del legado → `null`>

## Cobertura de reglas sin casos en el golden

| Regla | Por qué no hay caso | Cómo se cubre                    |
| ----- | ------------------- | -------------------------------- |
| RN-.. | ...                 | Prueba unitaria `<clase#método>` |

## Cómo reproducir

1. `docker compose up -d` (solo si la suite completa lo necesita).
2. `cd service && ./mvnw -B verify`.
3. Revisa `<módulo>/target/paridad-resumen.txt`.
```
