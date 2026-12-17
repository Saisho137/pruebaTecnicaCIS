# Reglas de negocio — Simulación de retiro parcial de cesantías

> Documento funcional v1.3 — Análisis Funcional Cesantías — última revisión: 2016.
> Las reglas de este documento son ficticias y se usan solo para la prueba técnica.

## 1. Objetivo

Permitir que el afiliado simule cuánto puede retirar de sus cesantías antes de radicar la solicitud formal.

## 2. Motivos de retiro

| Código | Motivo | Estado |
| --- | --- | --- |
| VI | Vivienda (compra, construcción, mejora) | Activo |
| ED | Educación (propia, cónyuge o hijos) | Activo |
| CA | Calamidad doméstica | En evaluación |

Cualquier otro motivo se rechaza con **R01**.

## 3. Condiciones

1. Para vivienda el afiliado debe tener **mínimo un año** de afiliación al fondo.
2. Para educación el retiro no puede superar el valor de la matrícula certificada por la institución.
3. Se puede retirar hasta el **90% del saldo disponible**, descontando previamente los embargos vigentes.
4. El saldo neto nunca puede ser negativo. Si después de descontar embargos no queda saldo, la solicitud se rechaza con **R03**.

## 4. Cálculo del monto

- Máximo a retirar = (saldo disponible − embargos) × 90%.
- El valor resultante se **redondea al peso más cercano**.
- Si el afiliado pide más del máximo, se aprueba el máximo (aprobación parcial).

## 5. Fecha de valoración

Las solicitudes radicadas **después del día 25** del mes se valoran el siguiente día hábil. Las demás se valoran el mismo día de radicación.

## 6. Códigos de respuesta

| Código | Significado |
| --- | --- |
| A00 | Aprobado por el valor solicitado |
| A01 | Aprobado por un valor menor al solicitado |
| R01 | Motivo no válido |
| R02 | No cumple antigüedad |
| R03 | Sin saldo disponible |
