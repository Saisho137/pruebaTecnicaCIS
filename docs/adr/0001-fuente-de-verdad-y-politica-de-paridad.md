# ADR-0001: Fuente de verdad y política de paridad

- Estado: Aceptado; el panel de negocio confirmó los puntos 2, 3 y 4 del contexto el 2026-12-22
- Fecha: 2026-12-22

## Contexto

Hay tres fuentes sobre el comportamiento de RETCES01:

- `legacy/RETCES01.rpgle`: lo que corre hoy en producción.
- `docs/reglas-negocio.md` v1.3: documento funcional, revisado por última vez en 2016.
- `golden/casos.csv`: 200 salidas actuales del legado.

Una simulación del RPG en un script desechable reproduce el golden 200/200, sin ninguna diferencia. Para lograrlo hay que aplicar el código tal cual está; el doc no basta. El código y el doc se contradicen en estos puntos:

1. Redondeo: el doc pide "redondear al peso más cercano"; el código trunca (`packed(13:0)` sin half-adjust). Son unos 21 casos del golden, y todos coinciden con el truncamiento.
2. Embargo mayor que saldo: el doc pide R03; el código usa `%abs` (parche CRV 2016) y aprueba. Casos C034, C061, C170 y C188.
3. Festivos: el doc dice "siguiente día hábil"; la tabla `**CTDATA` solo cubre 2023–2024, así que el legado valora en festivos de 2025 en adelante. Casos C024, C030, C080, C109 y C115.
4. Antigüedad para vivienda: el doc pide "mínimo un año"; el código cuenta meses calendario sin mirar días, y 364 días pasan como 12 meses. Casos C014, C018, C078, C132 y C134.
5. El doc no menciona R04 (monto inválido) ni R99 (solicitud no existe). Calamidad (CA) aparece "en evaluación" en el doc; el código la rechaza con R01 y `srCalamidad` es código muerto.

## Decisión

1. Código y golden definen el comportamiento de referencia, y contra ellos se mide la paridad. El doc es fuente secundaria: completa la intención, pero no corrige al código.
2. Una diferencia con el golden solo se acepta si cumple dos condiciones: es un defecto del legado con riesgo de negocio o regulatorio, y queda en el registro de desviaciones con caso, regla, causa y aprobación. El panel aprobó corregir estos dos defectos, sin forzar la paridad y documentando cada diferencia:
   - Festivos vencidos (5 casos): el kit entrega `docs/festivos-colombia-2025-2027.csv` y el doc exige día hábil.
   - Embargo mayor que saldo (4 casos): aprobar un retiro cuando el embargo supera el saldo contradice la regla 3.4 del doc. Se responde R03 y no se replica el `%abs`.
3. Se conserva el comportamiento del legado en:
   - el truncamiento;
   - la antigüedad por meses calendario, que el panel confirmó y quedó registrada como deuda técnica DT-01;
   - el orden de validación R04 → R01 → R03 → R02;
   - CA → R01;
   - valorar el mismo día cuando la radicación es el día 25 o antes, aunque no sea hábil.
4. En los rechazos, la fecha de valoración es `null` en la API y en la base, en lugar de `0001-01-01`, y el monto aprobado es 0. Se trata como equivalencia de representación, no como desviación.
5. La prueba de paridad falla ante cualquier diferencia que no esté en el registro de desviaciones.

## Alternativas descartadas

- Tomar el doc como fuente de verdad: está incompleto (le faltan R04 y R99) y el golden contradice su regla de redondeo en el 100 % de los casos afectados.
- Replicar el 100 % del legado, defectos incluidos: daría 200/200, pero sería una coincidencia forzada que perpetúa la aprobación de retiros sobre saldos embargados y la valoración en festivos.

## Consecuencias

- Paridad esperada: 191/200 coincidencias y 9 diferencias explicadas en `reports/paridad.md`.
- R03 no tiene casos en el golden; se cubre con pruebas unitarias.
- El detalle de las reglas, las desviaciones (D-01 y D-02) y la deuda técnica está en `spec/spec.md`.
