# Cierre de una porción: cobertura, mutación y trazabilidad

Lee esto en el paso 5 de la skill `pruebas-tdd`. Umbrales de JaCoCo: `CLAUDE.md` (Estándares técnicos). El porcentaje del módulo no es la meta; lo que buscas son las líneas y ramas **nuevas** que ninguna prueba ejercita.

## 1. Líneas nuevas sin cubrir

Genera el reporte del módulo tocado (o el agregado, si la porción cruza módulos), desde `service/`:

```bash
./mvnw -B -pl <módulo> -am test jacoco:report
# HTML: <módulo>/target/site/jacoco/index.html — rombo amarillo = rama cubierta a medias
# XML:  <módulo>/target/site/jacoco/jacoco.xml
# Agregado (lo produce `verify`): target/site/jacoco-aggregate/ del módulo que lo declare en el pom
```

Cruza el XML con el diff contra `main`, desde la raíz del repo. Lista cada línea añadida que tiene instrucciones o ramas sin cubrir:

```bash
python3 - origin/main service/domain/model/target/site/jacoco/jacoco.xml <otros jacoco.xml> <<'EOF'
import re, subprocess, sys, xml.etree.ElementTree as ET
base, reports = sys.argv[1], sys.argv[2:]
mb = subprocess.run(["git", "merge-base", base, "HEAD"], capture_output=True, text=True, check=True).stdout.strip()
diff = subprocess.run(["git", "diff", "-U0", mb, "--", "service"], capture_output=True, text=True, check=True).stdout
added, path = {}, None
for l in diff.splitlines():
    if l.startswith("+++ "):
        path = l[6:] if l.startswith("+++ b/") else None
    elif l.startswith("@@") and path and "/src/main/java/" in path:
        start, _, n = re.search(r"\+(\d+)(,(\d+))?", l).groups()
        added.setdefault(path.split("/src/main/java/")[1], set()).update(range(int(start), int(start) + int(n if n is not None else 1)))
for rep in reports:
    for pkg in ET.parse(rep).getroot().iter("package"):
        for sf in pkg.iter("sourcefile"):
            lines = added.get(f"{pkg.get('name')}/{sf.get('name')}", set())
            for ln in sf.iter("line"):
                nr, mi, mbr = int(ln.get("nr")), int(ln.get("mi")), int(ln.get("mb"))
                if nr in lines and (mi or mbr):
                    print(f"{pkg.get('name')}/{sf.get('name')}:{nr}  instrucciones sin cubrir={mi}  ramas sin cubrir={mbr}")
EOF
```

Sin salida = todo lo añadido está cubierto. El script incluye los cambios sin commitear porque compara el árbol de trabajo con el merge-base.

Para cada línea listada, en este orden de riesgo: cálculo de dinero y truncamiento, orden de evaluación y rechazos, fechas y calendario, mapeo de errores HTTP, y al final lo trivial (accesores, mapeos directos). Escribe la prueba de un caso de negocio que la ejercita, o deja escrita en el resumen la razón para no cubrirla.

Terminado cuando: cada línea listada tiene una prueba nueva o una justificación escrita.

## 2. Mutación manual

La cobertura dice que la línea se ejecutó; la mutación dice si alguna prueba habría fallado al cambiarla. El build no trae una herramienta de mutación: hazla a mano sobre el diff.

1. Elige 2–4 puntos de riesgo del cambio. Candidatos en este dominio: `<` ↔ `<=` en los 12 meses de antigüedad o en el día 25; `RoundingMode.DOWN` → `HALF_UP`; invertir dos reglas del orden R04 → R01 → R03 → R02; `min` ↔ `max` en tope o monto aprobado; quitar el salto de festivos o de fin de semana; quitar un `onErrorResume`/`switchIfEmpty`; devolver vacío en vez de error fuera de cobertura.
2. Aplica **una** mutación y corre `./mvnw -B -pl <módulo> -am test`. Debe quedar rojo.
3. Revierte con `git restore <archivo>` (o deshaciendo el cambio si el archivo tenía trabajo sin commitear) y confirma con `git diff` que solo queda tu trabajo.
4. Si siguió verde, falta la prueba del borde exacto o la aserción es débil: escríbela y repite la mutación hasta verla morir. Una mutación sin efecto observable (equivalente) se anota como tal y se descarta.

Terminado cuando: cada mutación elegida pone al menos una prueba en rojo o está anotada como equivalente, y el árbol de trabajo no conserva ninguna mutación.

## 3. Pruebas débiles

Revisa las pruebas nuevas o tocadas buscando:

- Sin aserción, o solo `isNotNull()`, `isPositive()`, `hasSize(...)` cuando hay un valor concreto que afirmar.
- `verifyComplete()` o `expectNextCount(1)` sin `assertNext` en un `Mono` que debe emitir un valor.
- Valor esperado recalculado con la misma fórmula que el código (tautología): el esperado sale de la spec, del Gherkin o del golden como literal.
- Aserción sobre lo que el propio doble devuelve, sin pasar por la lógica bajo prueba.
- Error de un gateway simulado como un resultado "fallido" en vez de `Mono.error(...)`: así la rama de manejo de errores nunca se ejecuta.

Ayuda rápida, archivos de prueba sin ninguna aserción reconocible:

```bash
grep -rL --include='*Test.java' -E 'assertThat|assertThatThrownBy|assertSoftly|StepVerifier|expectStatus|verify\(|ArchRule' service
```

Terminado cuando: ninguna prueba nueva o tocada cae en estos patrones.

## 4. Trazabilidad RN-xx

Desde la raíz del repo, reglas de la spec sin ninguna prueba que las nombre:

```bash
comm -23 <(grep -o 'RN-[0-9][0-9]' spec/spec.md | sort -u) <(grep -rho --include='*Test.java' 'RN-[0-9][0-9]' service | sort -u)
```

Terminado cuando: la salida está vacía, o solo lista reglas que la porción no toca y que otra porción pendiente cubrirá.

## 5. Build completo

```bash
cd service && ./mvnw spotless:apply && ./mvnw -B verify
```

Terminado cuando: `verify` pasa (pruebas, Checkstyle, JaCoCo, Enforcer y paridad). Si falla algo que no es una prueba, usa la skill `validacion-build`; si falla una prueba, [diagnostico.md](diagnostico.md).
