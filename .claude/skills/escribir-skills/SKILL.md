---
name: escribir-skills
description: Principios y checklist para crear o editar skills, agentes y comandos de .claude/ en este repo.
disable-model-invocation: true
---

# Escribir skills predecibles

Una skill existe para sacar determinismo de un sistema estocástico. La virtud raíz es la **predictibilidad**: que el agente siga el mismo _proceso_ en cada ejecución, aunque el texto que produzca varíe. Todo lo de abajo sirve a eso.

## Checklist de este repo

Una skill está lista cuando cumple todo esto:

1. Vive en `.claude/skills/<nombre>/SKILL.md`, con `name` igual a la carpeta y `description` en el frontmatter. Los archivos de apoyo van en la misma carpeta, enlazados desde `SKILL.md`.
2. La `description` empieza con la palabra guía de la skill y lista sus disparadores, uno por rama (ver "Descripción").
3. `SKILL.md` cabe en unas 150 líneas; lo que solo usa una rama está en un archivo hermano.
4. Cada paso termina en un criterio de terminado verificable.
5. Lo que ya dicen `CLAUDE.md`, la spec o un ADR se enlaza, no se repite.
6. Está en español; identificadores de código según la convención de nombres de `CLAUDE.md`.
7. Formateada con `npx --yes prettier@3 --write <archivo>` y registrada en la tabla "Arnés" de `CLAUDE.md`.

## Invocación

- **Invocada por el modelo** (con `description`): el agente la dispara solo y otras skills o comandos la alcanzan. Paga **carga de contexto**: la descripción ocupa la ventana en cada turno.
- **Invocada por el usuario** (`disable-model-invocation: true`): solo la persona la llama por su nombre. Cero carga de contexto, pero la persona tiene que recordar que existe (**carga cognitiva**). La `description` pasa a ser un resumen de una línea para humanos.

Elige invocación por el modelo solo si el agente o un comando necesitan alcanzarla. Esta skill es invocada por el usuario.

## Descripción

Hace dos trabajos: decir qué es la skill y listar las **ramas** que la disparan. Cada palabra cuesta contexto en cada turno, así que se poda más que el cuerpo:

- Pon primero la **palabra guía**: el término que la persona y los documentos usan cuando quieren esa skill (_paridad_, _CQRS_, _TDD_).
- Un disparador por rama. Sinónimos de la misma rama son duplicación: colápsalos.
- Deja fuera lo que el cuerpo ya explica.

## Jerarquía de información

Dos tipos de contenido, ordenados por qué tan pronto los necesita el agente:

1. **Pasos** en `SKILL.md`: acciones en orden. Cada uno termina en un **criterio de terminado** _verificable_ (el agente distingue hecho de no hecho) y, donde importa, _exhaustivo_ ("cada regla RN tocada tiene una prueba que la nombra", no "escribe pruebas"). Un criterio vago invita a la **terminación prematura**.
2. **Referencia** en `SKILL.md`: reglas, tablas y definiciones que se consultan. Una lista plana de reglas está bien; un criterio exigente ("cada regla aplicada") también la vuelve exhaustiva.
3. **Referencia divulgada**: un `.md` hermano al que se llega por un **puntero de contexto**. La redacción del puntero, no el archivo, decide cuándo y con qué fiabilidad el agente lo abre: di _cuándo_ leerlo.

**Divulgación progresiva**: deja en `SKILL.md` lo que toda rama necesita y mueve detrás de un puntero lo que solo algunas usan. **Co-ubicación**: la definición, las reglas y las salvedades de un concepto van juntas bajo un mismo encabezado.

## Cuándo dividir

- **Por invocación**: crea otra skill invocada por el modelo cuando hay una palabra guía distinta que debe dispararla sola, o un comando necesita alcanzarla.
- **Por secuencia**: separa pasos cuando los que vienen después tientan al agente a apurar el actual.

Cada división cuesta carga de contexto o cognitiva: divide solo cuando ese alcance independiente vale lo que cuesta.

## Palabras guía

Un concepto compacto que ya existe en el preentrenamiento del modelo y que ancla un comportamiento con pocos tokens (_rojo_ para "la prueba falla de verdad", _ajustado_ para "rápido, determinista y barato"). Cuando una idea aparece explicada en tres frases o en tres lugares, busca la palabra que la reemplaza. Úsala igual en la descripción, en el cuerpo y en `CLAUDE.md`: el lenguaje compartido hace que la skill se dispare de forma más fiable.

## Poda

- **Fuente única**: cada significado vive en un solo lugar; cambiar un comportamiento es editar una línea.
- **Relevancia**: cada línea sigue afectando lo que la skill hace hoy.
- **No-op**: prueba cada frase por separado. Si el modelo ya lo haría sin ella, bórrala entera; no la reescribas.

## Modos de falla

| Falla                 | Síntoma                                             | Cura                                                                                                          |
| --------------------- | --------------------------------------------------- | ------------------------------------------------------------------------------------------------------------- |
| Terminación prematura | El agente da un paso por hecho antes de tiempo      | Afila el criterio de terminado; si sigue, divide por secuencia                                                |
| Duplicación           | El mismo significado en dos lugares                 | Deja una fuente y enlaza                                                                                      |
| Sedimento             | Capas viejas que nadie se atreve a quitar           | Poda en cada edición                                                                                          |
| Expansión             | `SKILL.md` demasiado largo aunque todo esté vigente | Divulga referencia, divide por rama                                                                           |
| No-op                 | Frases que no cambian el comportamiento             | Bórralas, o usa una palabra guía más fuerte                                                                   |
| Negación              | "No hagas X" vuelve X más presente                  | Escribe en positivo lo que hay que hacer; deja la prohibición solo como guardarraíl duro y con su alternativa |

Adaptado al español y a este repo a partir de la skill `writing-great-skills`.
