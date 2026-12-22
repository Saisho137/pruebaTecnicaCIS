---
name: pruebas-tdd
description: Pruebas y TDD (rojo → verde → refactor) del servicio Java/WebFlux de service/. Úsala al escribir o cambiar código o pruebas en service/, al cerrar una porción midiendo la cobertura del cambio y si las pruebas atrapan defectos, o cuando una prueba queda roja o intermitente sin que lo esperes.
---

# Pruebas y TDD en el servicio de retiros

Cada regla de `spec/spec.md` tiene una prueba que se pone **roja** si la regla se rompe. Ver el rojo es la evidencia; la cobertura es un síntoma. Las reglas de stack, dinero, fechas y umbrales están en `CLAUDE.md`; esta skill dice cómo aplicarlas en las pruebas. La paridad contra `golden/casos.csv` es de la skill `paridad-golden`.

- Al cerrar la porción (paso 5): lee [cobertura-y-calidad.md](cobertura-y-calidad.md).
- Si una prueba está roja sin que lo esperes, o pasa a veces: lee [diagnostico.md](diagnostico.md) antes de tocar código o prueba. Si lo que falla es Spotless, Checkstyle, JaCoCo o Enforcer, usa la skill `validacion-build`.

## Paso 1. Árbol de casos

Lista los casos de la porción en este orden: camino feliz más simple, rechazos y validaciones, bordes (spec §8) y desviaciones (D-xx) que la tocan. Asigna cada caso a un módulo con la tabla de [Qué probar en cada módulo](#qué-probar-en-cada-módulo).

Terminado cuando: cada `RN-xx`, escenario Gherkin y borde de §8 que toca la porción tiene al menos un caso en el árbol, con su módulo.

## Paso 2. Rojo

Escribe **una** prueba para el siguiente caso del árbol y córrela sola, desde `service/`:

```bash
./mvnw -B -pl <módulo> -am test -Dtest='<Clase>Test' -Dsurefire.failIfNoSpecifiedTests=false
./mvnw -B -pl <módulo> -am test -Dtest='<Clase>Test#<metodo>' -Dsurefire.failIfNoSpecifiedTests=false
```

`<módulo>` es la ruta (`domain/model`, `domain/usecase`, `infrastructure/entry-points/reactive-web`…). `-am` compila los módulos de los que depende; `-Dsurefire.failIfNoSpecifiedTests=false` evita que fallen los módulos sin esa clase.

Terminado cuando: la prueba compila, nombra su `RN-xx` y falla **por su aserción** con el valor esperado de la spec. Si pasa sin implementación, su aserción es débil o el caso ya estaba cubierto: corrígela hasta verla roja.

## Paso 3. Verde

Implementa lo mínimo que exige esa prueba; la lógica que ninguna prueba roja pide va a un caso nuevo del árbol.

Terminado cuando: esa prueba pasa y `./mvnw -B -pl <módulo> -am test` sigue verde.

## Paso 4. Refactor y siguiente caso

Limpia código y prueba con la red puesta y vuelve al paso 2 con el siguiente caso. Commit por porción coherente (prueba + código), como dice `CLAUDE.md`.

Terminado cuando: el árbol no tiene casos pendientes y el módulo está verde tras el último refactor.

## Paso 5. Cierre de la porción

Sigue [cobertura-y-calidad.md](cobertura-y-calidad.md): cobertura de las líneas nuevas, mutación manual de los puntos de riesgo, trazabilidad `RN-xx` y `./mvnw spotless:apply && ./mvnw -B verify`.

Terminado cuando: toda línea o rama nueva sin cubrir está cubierta o justificada por escrito, cada mutación elegida pone alguna prueba en rojo, la lista de `RN-xx` sin prueba está vacía y `verify` pasa. Resume en 2–3 líneas qué quedó probado, qué no y por qué.

## Qué probar en cada módulo

| Módulo                                | Qué se prueba                                                                                                                                                                                                                                           | Con qué                                                                                      |
| ------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------- |
| `domain/model`                        | `PoliticaRetiro`: RN-02…RN-10, orden de evaluación, truncamiento, bordes de §8. Invariantes de los value objects. Aquí vive la mayoría de los casos.                                                                                                    | JUnit 5 + AssertJ, parametrizadas. Calendario con un doble en memoria. Sin Spring ni Reactor |
| `domain/usecase`                      | Comando: guarda una vez lo simulado (RN-11), no guarda ante 422, propaga un `Mono.error` del gateway. Consulta: no escribe nunca, vacío ante id inexistente (RN-01).                                                                                    | `StepVerifier` + Mockito o fakes de los gateways; `PoliticaRetiro` real                      |
| `entry-points/reactive-web`           | Contrato HTTP: 201 + `Location`, 200, 400 con el campo en `errores` del envelope (decimales, dígitos de más, patrón de motivo, cuerpo malformado), 404 R99, 422, 429, repetición idempotente (RN-12), nombres JSON de la spec, error sin traza interna. | `@WebFluxTest` + `WebTestClient`; casos de uso con `@MockitoBean`                            |
| `driven-adapters/r2dbc-postgresql`    | Guardar → consultar con las migraciones Flyway reales: escala de `BigDecimal`, `fechaValoracion` nula, id inexistente → `Mono` vacío.                                                                                                                   | Testcontainers PostgreSQL 16 (ADR-0003)                                                      |
| `driven-adapters/calendario-festivos` | Carga del CSV, festivos conocidos, bordes 2025-01-01 y 2027-12-31, fecha fuera de cobertura.                                                                                                                                                            | JUnit 5 + AssertJ                                                                            |
| `applications/app-service`            | Reglas de arquitectura de ADR-0002; flujo POST → GET por `Location` y 400 que no guarda.                                                                                                                                                                | ArchUnit; `@SpringBootTest(webEnvironment = RANDOM_PORT)` + Testcontainers                   |

Una regla de negocio se prueba en el dominio; las capas de afuera prueban su contrato con un caso representativo, no recalculan la regla.

## Convenciones

- Clase `<ClaseBajoPrueba>Test` en el mismo paquete; las que levantan Testcontainers, `<Clase>IntegrationTest`.
- Método en español que describe el comportamiento (`rechazaConR04CuandoElMontoEsCero`) y `@DisplayName` que empieza por la regla: `"RN-02: monto solicitado ≤ 0 → R04"`. `@Nested` por regla cuando la clase crece.
- Given / when / then separados por una línea en blanco.
- Una razón para fallar: un comportamiento por prueba. Varias aserciones sobre el mismo resultado (código, monto y fecha) van juntas con `assertSoftly` o `satisfies`.
- Afirma el valor concreto de la spec: `isEqualByComparingTo(new BigDecimal("98798321"))`, `isEqualTo(LocalDate.parse("2025-11-27"))`.
- Excepciones con `assertThatThrownBy(...).isInstanceOf(...)`; en Reactor, `StepVerifier.create(...).expectErrorSatisfies(...)`.
- Reactor con `StepVerifier`: `assertNext(...)` sobre lo emitido y `verifyComplete()`; demoras con `StepVerifier.withVirtualTime`.
- Mockito para gateways y, en el controlador, casos de uso. `verify(...)` solo cuando la interacción es el comportamiento (guarda una vez; la consulta no escribe: `verifyNoInteractions`).

## Datos de prueba

- Valores sintéticos tomados del Gherkin o del golden. Credenciales, hosts e identificaciones en fixtures tienen formato evidentemente falso.
- Un Object Mother o builder por módulo en `src/test/java` (por ejemplo `SolicitudesDePrueba.viviendaValida()` con métodos `con...`): parte de "una solicitud válida" del Gherkin y cada prueba cambia solo el campo de su caso. Una constante de prueba vive en un solo lugar.
- Dinero desde texto con la escala del DDS: `new BigDecimal("22212395.12")`. Compara con `isEqualByComparingTo`; usa `isEqualTo` solo cuando la escala es lo que se prueba (persistencia, JSON).
- Fechas con `LocalDate.of`/`parse`. El "ahora" sale de `Clock.fixed(Instant.parse("2025-02-08T15:00:00Z"), ZoneOffset.UTC)` inyectado; `fechaCreacion` se afirma contra ese reloj.
- Ids con `UUID.fromString(...)` cuando la prueba los compara; si los genera el caso de uso, afirma que el guardado y el devuelto son el mismo.
- Datos deterministas: valores fijos en lugar de generadores aleatorios (Podam, Faker, `Random`).

## Del Gherkin a pruebas parametrizadas

Cada `Escenario` de spec §9 es al menos una prueba; cada `Esquema del escenario` es un `@ParameterizedTest` con una fila por línea de `Ejemplos`. Los bordes de §8 y las desviaciones D-xx llevan su fila con el id en el nombre.

```java
@ParameterizedTest(name = "RN-04: saldo {0} − embargos {1} ≤ 0 → R03")
@CsvSource(textBlock = """
        1000000.00,   1000000.00
        129823063.35, 214520042.24
        """)
void rechazaConR03SinSaldoNeto(BigDecimal saldo, BigDecimal embargos) {
    var solicitud = SolicitudesDePrueba.viviendaValida().conSaldo(saldo).conEmbargos(embargos);

    var resultado = politica.evaluar(solicitud);

    assertThat(resultado.codigo()).isEqualTo(CodigoResultado.R03);
    assertThat(resultado.montoAprobado()).isEqualByComparingTo(BigDecimal.ZERO);
}
```

JUnit convierte el texto a `BigDecimal` y a `LocalDate` ISO; una celda vacía sin comillas llega como `null`. Usa `@MethodSource` cuando la fila necesita un objeto armado. Los nombres de clases del ejemplo son ilustrativos: usa los de `domain/model`.

## Guardarraíles

| En lugar de                                                                     | Haz                                                                           |
| ------------------------------------------------------------------------------- | ----------------------------------------------------------------------------- |
| `@Disabled`, `assume*`, `@Testcontainers(disabledWithoutDocker = true)`         | Arregla la causa; sin Docker la prueba falla y se diagnostica como entorno    |
| `Thread.sleep` o esperas con tiempo real                                        | `StepVerifier.withVirtualTime` o sincronizar sobre la señal esperada          |
| `LocalDate.now()`, `Instant.now()` en prueba o código                           | `Clock.fixed(...)` inyectado                                                  |
| Mock o spy de `PoliticaRetiro`, entidades, value objects o la clase bajo prueba | Instancias reales; dobles solo para gateways y casos de uso en el controlador |
| Aserciones sobre `toString()` o texto de logs                                   | Aserciones sobre campos, códigos y respuestas HTTP                            |
| `block()` en la prueba                                                          | `StepVerifier`                                                                |
| `double`, `float`, `new BigDecimal(double)` en esperados                        | `new BigDecimal("…")`                                                         |
| H2 u otra base en memoria                                                       | Testcontainers PostgreSQL 16                                                  |
| `@SpringBootTest` para dominio o casos de uso                                   | Prueba unitaria con `new` y dobles de los gateways                            |
| Reflexión sobre privados, `@TestMethodOrder`, estado estático compartido        | Probar por la API pública; cada prueba prepara y limpia su propio estado      |
| Debilitar la aserción o borrar el caso para ponerla en verde                    | Diagnosticar con [diagnostico.md](diagnostico.md)                             |
