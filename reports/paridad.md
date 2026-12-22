# Reporte de paridad — RETCES01 → servicio de retiros parciales

- Fecha de ejecución: 2026-12-22
- Commit del código evaluado: `82b21ab`
- Comando: `cd service && ./mvnw -B verify`
- Prueba: `service/domain/model/src/test/java/co/com/proteccion/cis/retiros/model/simulacion/GoldenParityTest.java`
- Casos: 200 de `golden/casos.csv`
- Resumen de la ejecución: `service/domain/model/target/paridad-resumen.txt`

## Resultado

| Métrica                               | Valor                                                        |
| ------------------------------------- | ------------------------------------------------------------ |
| Coincidencias exactas                 | 191 / 200                                                    |
| Desviaciones registradas y observadas | 9                                                            |
| Diferencias no registradas            | 0 (si no es 0, la prueba falla y este reporte no se publica) |

Antes de construir, un script desechable que aplica la spec a los 200 casos dio el mismo resultado: 191 coincidencias y exactamente estas 9 diferencias.

## Desviaciones aprobadas

| Id   | Casos                        | Regla | Legado                                                       | Servicio                                                                | Causa                                                                                  | Aprobación               |
| ---- | ---------------------------- | ----- | ------------------------------------------------------------ | ----------------------------------------------------------------------- | -------------------------------------------------------------------------------------- | ------------------------ |
| D-01 | C024, C030, C080, C109, C115 | RN-09 | Valora en festivos de 2025+ (tabla interna 2023–2024)        | Siguiente día hábil con el calendario 2025–2027; código y monto iguales | La tabla de festivos del legado está vencida desde 2025 (C-03)                         | Panel, P-01 (2026-12-22) |
| D-02 | C034, C061, C170, C188       | RN-04 | A00: `%abs` convierte el neto negativo en positivo y aprueba | R03, monto 0 y fecha `null`                                             | El parche de 2016 escondía una caída y aprobaba retiros sobre saldos embargados (C-02) | Panel, P-02 (2026-12-22) |

Detalle de D-01:

| Caso | Legado     | Servicio   |
| ---- | ---------- | ---------- |
| C024 | 2026-05-01 | 2026-05-04 |
| C030 | 2026-06-29 | 2026-06-30 |
| C080 | 2026-11-02 | 2026-11-03 |
| C109 | 2025-06-30 | 2025-07-01 |
| C115 | 2026-06-29 | 2026-06-30 |

## Equivalencias de representación (no son desviaciones)

- Fecha de valoración en los rechazos: el legado graba `0001-01-01` y el golden la trae vacía; el servicio responde `null` (C-07).

## Cobertura de reglas sin casos en el golden

| Regla                               | Por qué no hay caso                        | Cómo se cubre                                                                                       |
| ----------------------------------- | ------------------------------------------ | --------------------------------------------------------------------------------------------------- |
| RN-04 con saldo = embargos (neto 0) | El golden no lo trae                       | `PoliticaRetiroTest$SaldoNeto#rechazaConR03`                                                        |
| RN-07 con matrícula 0 (DT-04)       | El golden no lo trae                       | `PoliticaRetiroTest$TopeEducacion#matriculaCero`                                                    |
| RN-09 fuera de cobertura (422)      | El legado no tenía cobertura que verificar | `PoliticaRetiroTest$FechaValoracion#sinCobertura`, `CalendarioFestivosTest#fueraDeCobertura`        |
| RN-01 (R99)                         | Es de la consulta, no de la simulación     | `ConsultarSimulacionUseCaseTest#noEncuentra`, `SimulacionQueryControllerTest#inexistente`, e2e      |
| RN-11 (persistencia)                | El golden no persiste                      | `SimularRetiroUseCaseTest`, `SimulacionR2dbcAdapterIntegrationTest`, `SimulacionE2eIntegrationTest` |
| RN-12 (idempotencia)                | No existe en el legado                     | `SimularRetiroUseCaseTest$ConClave`, `SimulacionE2eIntegrationTest#idempotente`                     |

## Cómo reproducir

1. Docker en marcha (las pruebas de persistencia y e2e usan Testcontainers; con Colima, exporta `TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock`).
2. `cd service && ./mvnw -B verify`.
3. Revisa `service/domain/model/target/paridad-resumen.txt`.
