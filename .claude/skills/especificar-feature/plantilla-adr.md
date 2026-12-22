# Plantilla: ADR

Archivo `docs/adr/000N-<slug-en-kebab-case>.md`, con el siguiente número libre. Una decisión por ADR: si pasa de una pantalla, sepáralo.

```markdown
# ADR-000N: <decisión en una frase>

- Estado: Propuesto
- Fecha: <aaaa-mm-dd>

## Contexto

<Qué exige el reto o el negocio, qué restricciones pesan (Maven, Java 21, WebFlux, CI, costo de build) y qué no se sabe. Cita RN, C-xx o ADR previos.>

## Decisión

<Qué se hace, en pasos numerados y verificables, y cómo se fuerza: build, ArchUnit, prueba o revisión.>

## Alternativas descartadas

- <Alternativa>: <por qué no, con el criterio que pesó: complejidad, costo, contrato del kit, riesgo, experiencia del equipo>.

## Consecuencias

- <Qué se vuelve más fácil.>
- <Qué se vuelve más difícil o más caro de mantener.>
- <Qué hay que revisar más adelante (DT-xx o P-xx).>
```

## Reglas

- Nace **Propuesto** y pasa a **Aceptado** con la aprobación de la Puerta 1, en el mismo commit que el delta de spec.
- Para cambiar una decisión aceptada, escribe un ADR nuevo con `Estado: Aceptado; reemplaza a ADR-000M` y cambia solo la línea de estado del anterior a `Reemplazado por ADR-000N`.
- Lista al menos dos alternativas reales, incluida la que alguien podría reabrir, y al menos una consecuencia negativa.
- Si el ADR es nuevo, agrégalo a la lista de ADR de `CLAUDE.md` (sección Dominio).
