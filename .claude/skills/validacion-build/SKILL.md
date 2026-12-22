---
name: validacion-build
description: Validación del build de service/ hasta dejarlo en verde con un ciclo de autocorrección acotado. Úsala antes de cada commit que toque service/, cuando `verify` o el hook de push fallan, o cuando el build pasa en local y falla en el CI.
---

# Validación del build: de rojo a verde antes del commit

Verde significa: `verify` completo termina en `BUILD SUCCESS`, sin flags de salto, con el JDK 21 y la herramienta que usa el CI. Solo un build verde se commitea. Los comandos base y los estándares que se validan están en `CLAUDE.md` (Estándares técnicos y Comandos); si el `pom.xml` padre dice otra cosa, manda el `pom.xml`.

Cuando algo falle, abre [fallos-y-entorno.md](fallos-y-entorno.md): tiene cómo leer cada tipo de fallo (Spotless, Checkstyle, Enforcer, compilación, pruebas, JaCoCo, ArchUnit, Testcontainers, contexto de Spring Boot), las trampas de entorno y cómo reproducir el CI en local.

## Paso 1. Entorno

```bash
java -version                              # 21
cd service && ./mvnw -v                    # Maven 3.9+ con "Java version: 21"; sin service/mvnw (antes de R3): mvn -v
docker info >/dev/null && echo docker-ok   # Testcontainers lo necesita
```

Usa `./mvnw` si existe `service/mvnw` y `mvn` si no; el wrapper fija la versión del CI.

**Terminado cuando** las tres comprobaciones dan Java 21, Maven 3.9+ y `docker-ok`. Si alguna no, resuélvela con las trampas de entorno antes de tocar código.

## Paso 2. Formato

`./mvnw -B spotless:apply` desde `service/`. El formato lo escribe Spotless, no tú.

**Terminado cuando** el comando termina en `BUILD SUCCESS`. Si falla, el código no parsea: trátalo como error de compilación.

## Paso 3. Iterar acotado

Mientras corriges, compila y prueba solo el módulo tocado y sus dependencias:

```bash
./mvnw -B -pl domain/usecase -am verify
./mvnw -B -pl domain/usecase -am test -Dtest=SimularRetiroUseCaseTest -Dsurefire.failIfNoSpecifiedTests=false
```

Para una sola clase de prueba usa la fase `test`: con pocas pruebas JaCoCo no llega al umbral y el rojo sería falso.

**Terminado cuando** el módulo tocado está en verde con `-am`.

## Paso 4. Build completo

`./mvnw -B verify` desde `service/`. Es el único que evalúa los umbrales globales de JaCoCo, el reporte agregado y ArchUnit (en `app-service`). Si cambiaste un `pom.xml`, confirma la versión resuelta con `./mvnw -B dependency:tree -Dincludes=<groupId>:<artifactId>` y deja las versiones al BOM de Spring Boot salvo razón documentada.

**Terminado cuando** `verify` completo termina en `BUILD SUCCESS` sin flags de salto y sin pruebas nuevas en `@Disabled`.

## Paso 5. Ciclo de autocorrección

Si cualquier paso queda en rojo:

1. Muestra en el chat la primera causa real: el primer `[ERROR]` con contexto o el `Caused by:` más profundo, no el resumen final de Maven.
2. Clasifícala con [fallos-y-entorno.md](fallos-y-entorno.md). Si es una trampa de entorno, arréglala en el entorno y repite sin tocar código.
3. Di qué cambias y por qué, corrige y vuelve al Paso 3.

Detente y pregunta, con el diagnóstico, lo intentado y la hipótesis que te queda, cuando:

- el mismo fallo sigue rojo tras **3 intentos**;
- cada intento es más invasivo que el anterior;
- la corrección exige cambiar un umbral, una regla de calidad o de ArchUnit, la spec o un ADR;
- la prueba que falla parece ajena a tu cambio. Compruébala en `main` (por ejemplo con un `git worktree` en el scratchpad); si ya fallaba allí, repórtalo en vez de arreglarlo en este commit.

**Terminado cuando** el Paso 4 está en verde o la persona tiene la pregunta con el diagnóstico.

## Guardarraíles del verde

El verde se gana corrigiendo código o pruebas. Cada atajo tiene su alternativa:

| En lugar de                                                                                      | Haz                                                                                                |
| ------------------------------------------------------------------------------------------------ | -------------------------------------------------------------------------------------------------- |
| `-DskipTests`, `-Dmaven.test.skip` o cualquier `*.skip` (spotless, checkstyle, jacoco, enforcer) | Corre el build completo y corrige lo que falle                                                     |
| `@Disabled`, `assumeTrue` para esquivar, borrar o comentar pruebas, filtrar casos de paridad     | Arregla el código según la `RN-xx` de la spec; si la prueba está mal, corrígela explicando por qué |
| Bajar umbrales de JaCoCo o añadir exclusiones de cobertura                                       | Escribe pruebas para la lógica sin cubrir                                                          |
| Suprimir reglas de Checkstyle o congelar/editar reglas de ArchUnit                               | Corrige el código o mueve la dependencia a su capa                                                 |
| `spring.main.allow-bean-definition-overriding=true`                                              | Elimina o renombra el bean duplicado                                                               |
| Cambiar Testcontainers por H2                                                                    | Arranca Docker (H2 está descartado en ADR-0003)                                                    |

Si crees que una regla o un umbral está mal, propónlo a la persona con argumentos; si lo aprueba, el cambio va en su propio commit.

## Paso 6. Cierre

Reporta en el chat: «Build en verde», los comandos ejecutados, el conteo de pruebas (`Tests run`) y la cobertura si cambió. Ese resumen alimenta la descripción del PR.

**Terminado cuando** el resumen está en el chat; entonces commitea.
