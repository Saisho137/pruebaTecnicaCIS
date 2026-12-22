# Plantilla: prueba de paridad

Los nombres de clases del dominio son ilustrativos: usa los que existan en `domain/model`. La prueba vive en el módulo que contiene la política (en este repo, `domain/usecase` o `domain/model`) y no levanta Spring.

## Ruta del CSV desde Maven

En el `pom.xml` del módulo:

```xml
<plugin>
    <groupId>org.apache.maven.plugins</groupId>
    <artifactId>maven-surefire-plugin</artifactId>
    <configuration>
        <systemPropertyVariables>
            <golden.csv>${maven.multiModuleProjectDirectory}/../golden/casos.csv</golden.csv>
        </systemPropertyVariables>
    </configuration>
</plugin>
```

## Esqueleto JUnit 5

```java
class GoldenParityTest {

    private static final Path GOLDEN = Path.of(System.getProperty("golden.csv"));

    /** Desviaciones aprobadas (spec §7). casoId → resultado que debe dar el servicio. */
    private static final Map<String, Esperado> DESVIACIONES = Map.ofEntries(
            Map.entry("C024", Esperado.fecha("2026-05-04")), // D-01
            Map.entry("C034", Esperado.rechazo("R03"))        // D-02
            // ...una entrada por caso registrado
    );

    private static final List<String> coincidencias = new ArrayList<>();
    private static final List<String> desviacionesObservadas = new ArrayList<>();

    static Stream<CasoGolden> casos() throws IOException {
        try (var lineas = Files.lines(GOLDEN, StandardCharsets.UTF_8)) {
            return lineas.skip(1)
                    .map(l -> l.replace("\r", ""))
                    .filter(l -> !l.isBlank())
                    .map(CasoGolden::parse)
                    .toList()
                    .stream();
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("casos")
    void reproduceElLegadoODesviaComoEstaRegistrado(CasoGolden caso) {
        var resultado = politica.evaluar(caso.solicitud());
        var esperado = DESVIACIONES.getOrDefault(caso.id(), caso.salidaLegado());

        assertThat(resultado.codigo()).as(caso.id() + " código").isEqualTo(esperado.codigo());
        assertThat(resultado.montoAprobado()).as(caso.id() + " monto").isEqualByComparingTo(esperado.monto());
        assertThat(resultado.fechaValoracion()).as(caso.id() + " fecha").isEqualTo(esperado.fecha());

        (DESVIACIONES.containsKey(caso.id()) ? desviacionesObservadas : coincidencias).add(caso.id());
    }

    @AfterAll
    static void verificaTotalesYEscribeResumen() throws IOException {
        assertThat(coincidencias).hasSize(191);
        assertThat(desviacionesObservadas).containsExactlyInAnyOrderElementsOf(DESVIACIONES.keySet());
        Files.writeString(Path.of("target/paridad-resumen.txt"),
                "coincidencias=%d%ndesviaciones=%s%n".formatted(coincidencias.size(), desviacionesObservadas));
    }
}
```

## Reglas de la plantilla

- Compara `BigDecimal` con `isEqualByComparingTo`, no con `equals` (la escala difiere).
- Si el legado devuelve `0001-01-01` en los rechazos y el golden trae vacío, `CasoGolden.parse` lo convierte a `null`: es una equivalencia de representación, no una desviación.
- Las listas estáticas asumen ejecución secuencial de la clase; no actives paralelismo de JUnit para esta prueba.
