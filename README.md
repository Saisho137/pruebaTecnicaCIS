# Prueba técnica CIS — Desarrollador Senior AI-First

Bienvenido. En las próximas 4 horas vas a modernizar un programa legado del AS400 a un microservicio Spring Boot **dirigiendo agentes de IA, no escribiendo código a mano**. En el Centro de Ingeniería de Software (CIS) de Protección el desarrollador especifica, diseña el arnés de agentes, revisa con criterio lo que la IA produce y responde por el resultado. Eso es lo que queremos ver.

> Todo el contenido de este repositorio es **ficticio**: el programa, las reglas de negocio y los datos son sintéticos y no reflejan la normativa vigente de cesantías ni sistemas reales de Protección.

## Regla central

**Tú diriges, la IA escribe.** Puedes editar a mano especificaciones, prompts y configuración de agentes. El código de producción y de pruebas debe salir de Claude Code. Si corriges código a mano, regístralo en `AI_LOG.md` con el motivo.

## El caso: RETCES01

`RETCES01` es un programa RPG IV que simula el **retiro parcial de cesantías**. Recibe una solicitud y devuelve un código de resultado, el monto aprobado y la fecha de valoración. Tu tarea es llevarlo a un microservicio con **paridad funcional demostrada**.

| Ruta | Contenido |
| --- | --- |
| `legacy/RETCES01.rpgle` | Programa legado (RPG IV free-format) |
| `legacy/RETCESPF.dds` | Definición del archivo físico de solicitudes |
| `docs/reglas-negocio.md` | Documento funcional (escrito hace años, puede estar incompleto) |
| `docs/festivos-colombia-2025-2027.csv` | Calendario de festivos de referencia |
| `golden/casos.csv` | 200 casos sintéticos con la salida que produce hoy el legado |
| `service/` | Esqueleto Spring Boot 3 + Java 21 con estructura de Clean Architecture vacía |
| `docker-compose.yml` | PostgreSQL 16 local |
| `.github/workflows/ci.yml` | Pipeline mínimo de GitHub Actions (build, pruebas, detección de secretos con gitleaks) |
| Pull request abierto | `feature/auditoria-simulaciones` — lo revisas en el reto 4 |

## Agenda (240 minutos)

| Bloque | Minutos | Reto | Entregable al cierre |
| --- | --- | --- | --- |
| 0:00 – 0:15 | 15 | Arranque | Repo clonado, Claude Code funcionando |
| 0:15 – 1:00 | 45 | Reto 1: Especificar | `spec/spec.md` |
| 1:00 – 1:45 | 45 | Reto 2: Armar el arnés | `CLAUDE.md` y `.claude/` |
| 1:45 – 3:00 | 75 | Reto 3: Construir con paridad | Servicio + `reports/paridad.md` |
| 3:00 – 3:30 | 30 | Reto 4: Revisar el PR | `reviews/pr-auditoria.md` |
| 3:30 – 4:00 | 30 | Defensa | 15 min demo + 15 min preguntas |

Los cortes son orientativos; tú administras el tiempo. Cada entregable va en commits con el prefijo del reto (`R1:`, `R2:`, `R3:`, `R4:`).

## Reto 1 — Especificar antes de construir (45 min)

Usa Claude Code para hacer ingeniería inversa de `RETCES01.rpgle` y contrasta el resultado con `docs/reglas-negocio.md` y con `golden/casos.csv`.

- Produce `spec/spec.md` con reglas numeradas, modelo de datos, códigos de resultado, casos borde y criterios de aceptación en Gherkin.
- Marca cada contradicción entre el código, el documento funcional y los casos dorados. Di qué fuente manda y por qué.
- Lista las preguntas que le harías al dueño de negocio. Puedes hacerle **hasta 3 preguntas al panel** durante la prueba.

## Reto 2 — Armar tu propio arnés de agentes (45 min)

Configura el repositorio para que cualquier miembro del CIS pueda continuar el trabajo con Claude Code. Mínimo:

- `CLAUDE.md` con contexto del dominio, reglas de arquitectura (Clean Architecture, CQRS, SOLID), convenciones y prohibiciones de seguridad. Máximo 150 líneas.
- Una **skill** en `.claude/skills/` reutilizable para futuras migraciones RPG → Java (por ejemplo, verificación de paridad contra casos dorados).
- Un **subagente revisor** en `.claude/agents/` con un foco claro (seguridad OWASP, arquitectura o paridad) y criterios de rechazo explícitos.
- Un **comando** en `.claude/commands/` que encadene especificación, generación y revisión.
- Un **hook** que impida algo concreto (por ejemplo, commits con secretos o sin pruebas verdes).

## Reto 3 — Construir con paridad demostrada (75 min)

Con tu arnés, genera el microservicio en `service/`.

- Comando: `POST /api/v1/retiros-parciales/simulaciones`. Consulta: `GET /api/v1/retiros-parciales/simulaciones/{id}`. Separados según CQRS.
- Dominio sin dependencias de framework; validación de entradas; códigos de resultado del legado.
- Pruebas unitarias generadas por IA y una **prueba de paridad** que ejecute los 200 casos de `golden/casos.csv` y reporte coincidencias.
- Meta: 100% de paridad **o** una explicación documentada de cada diferencia en `reports/paridad.md`. Una diferencia bien explicada vale más que una coincidencia forzada.

## Reto 4 — Revisar el pull request de otro desarrollador (30 min)

Hay un pull request abierto, **"Agrega auditoría de simulaciones"** (rama `feature/auditoria-simulaciones`). Revísalo con tu subagente revisor y con tu propio criterio.

- Deja comentarios en el PR, sobre las líneas del diff, como lo harías en el día a día: hallazgo, severidad y corrección propuesta. Cierra con una revisión de GitHub (Approve, Request changes o Comment).
- Toma una decisión: aprobar, pedir cambios o rechazar. Justifícala en `reviews/pr-auditoria.md`.
- Indica qué encontró el agente, qué encontraste tú y qué descartaste de lo que dijo el agente.

## Defensa (30 min)

Demo de 15 minutos: servicio corriendo, reporte de paridad y tu arnés en acción con un cambio en vivo que pedirá el panel. Luego 15 minutos de preguntas.

## Entregables (al minuto 210)

Lo que no esté en un commit no se evalúa.

- `spec/spec.md` y, si aplica, un ADR corto en `docs/adr/`.
- `CLAUDE.md` y `.claude/` (skill, subagente, comando, hook).
- Código y pruebas en `service/`, pipeline en verde.
- `reports/paridad.md`.
- `reviews/pr-auditoria.md`.
- `AI_LOG.md` (plantilla incluida).
- Transcripciones de tus sesiones de Claude Code en `sessions/`.

## Reglas

1. Herramienta principal: Claude Code con la licencia que entrega el CIS. El arnés debe ser tuyo: no uses configuraciones de terceros.
2. Se permite documentación pública y búsqueda web. No se permite ayuda de otra persona.
3. Solo los datos sintéticos de este repositorio.
4. Nada de secretos en el repositorio: las credenciales locales van por variables de entorno (ver `.env.example`).
5. Commits pequeños con prefijo de reto. El historial también se evalúa.
6. Hasta 3 preguntas de negocio al panel; se responden igual para todos los candidatos.

## Cómo arrancar

```bash
cp .env.example .env              # ajusta valores locales; .env no se versiona
docker compose up -d              # PostgreSQL local
cd service && mvn -B verify       # compila el esqueleto
```

Requisitos: Java 21, Maven 3.9+, Docker y Claude Code.

¡Éxitos!
